package com.example.data.icons

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Resources
import android.content.res.XmlResourceParser
import android.os.Build
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.res.ResourcesCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.w3c.dom.Element
import org.xmlpull.v1.XmlPullParser
import java.io.InputStream
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory

data class IconPackInfo(
  val packageName: String,
  val label: String,
  val icon: ImageBitmap?,
  val isCompatible: Boolean = true,
)

data class IconPackEntry(
  val packageName: String,
  val drawableName: String,
  val displayName: String,
  val resId: Int,
)

interface IconPackProvider {
  suspend fun loadIconPacks(): List<IconPackInfo>

  suspend fun loadPackIcons(packageName: String): List<IconPackEntry>

  suspend fun loadEntryBitmap(packageName: String, resId: Int): ImageBitmap?
}

class AndroidIconPackProvider(context: Context) : IconPackProvider {
  private val appContext = context.applicationContext
  private val thumbnailCache = LruCache<String, ImageBitmap>(120)

  override suspend fun loadIconPacks(): List<IconPackInfo> =
    withContext(Dispatchers.IO) {
      val pm = appContext.packageManager
      val candidates = linkedMapOf<String, IconPackInfo>()

      val intents =
        ICON_PACK_ACTIONS.map { action -> Intent(action) } +
          ICON_PACK_CATEGORIES.map { category ->
            Intent(Intent.ACTION_MAIN).apply { addCategory(category) }
          }

      for (intent in intents) {
        val resolved =
          runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
              pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
            } else {
              @Suppress("DEPRECATION")
              pm.queryIntentActivities(intent, 0)
            }
          }.getOrDefault(emptyList())

        for (info in resolved) {
          val pkg = info.activityInfo?.packageName ?: continue
          if (pkg == appContext.packageName || candidates.containsKey(pkg)) continue

          val label = info.loadLabel(pm)?.toString()?.trim().orEmpty().ifBlank { pkg }
          val iconBitmap =
            runCatching {
              val drawable = info.loadIcon(pm)
              AndroidIconStorageManager.drawableToScaledBitmap(drawable, PACK_ICON_PREVIEW_PX)
                .asImageBitmap()
            }.getOrNull()
          val compatible = hasAccessibleCatalog(pm, pkg)

          candidates[pkg] =
            IconPackInfo(
              packageName = pkg,
              label = label,
              icon = iconBitmap,
              isCompatible = compatible,
            )
        }
      }

      candidates.values.sortedWith(
        compareByDescending<IconPackInfo> { it.isCompatible }.thenBy { it.label.lowercase() }
      )
    }

  override suspend fun loadPackIcons(packageName: String): List<IconPackEntry> =
    withContext(Dispatchers.IO) {
      val res =
        runCatching { appContext.packageManager.getResourcesForApplication(packageName) }
          .getOrNull() ?: return@withContext emptyList()

      val rawDrawableNames = linkedSetOf<String>()

      // 1. Standard drawable.xml catalog (res/xml, assets, res/raw)
      parseResXml(res, packageName, "drawable", rawDrawableNames)
      parseAssetXml(res, "drawable.xml", rawDrawableNames)
      parseRawXml(res, packageName, "drawable", rawDrawableNames)

      // 2. Standard appfilter.xml mapping (res/xml, assets, res/raw)
      parseResXml(res, packageName, "appfilter", rawDrawableNames)
      parseAssetXml(res, "appfilter.xml", rawDrawableNames)
      parseRawXml(res, packageName, "appfilter", rawDrawableNames)

      // 3. String-array catalogs (ADW / IconShowcase / Polar)
      for (arrayName in CATALOG_ARRAY_NAMES) {
        runCatching {
          val arrayId = res.getIdentifier(arrayName, "array", packageName)
          if (arrayId != 0) {
            res.getStringArray(arrayId).forEach { entry ->
              val trimmed = entry.trim()
              if (isUsableDrawableName(trimmed)) {
                rawDrawableNames.add(trimmed)
              }
            }
          }
        }
      }

      val resolvedEntries = ArrayList<IconPackEntry>(rawDrawableNames.size)
      val seenResIds = HashSet<Int>(rawDrawableNames.size)

      for (drawableName in rawDrawableNames) {
        val resId = resolveDrawableResId(res, packageName, drawableName)
        if (resId != 0 && seenResIds.add(resId)) {
          resolvedEntries.add(
            IconPackEntry(
              packageName = packageName,
              drawableName = drawableName,
              displayName = formatDrawableDisplayName(drawableName),
              resId = resId,
            )
          )
        }
      }

      resolvedEntries.sortedBy { it.displayName.lowercase() }
    }

  override suspend fun loadEntryBitmap(packageName: String, resId: Int): ImageBitmap? {
    val cacheKey = "$packageName:$resId"
    thumbnailCache.get(cacheKey)?.let { return it }

    return withContext(Dispatchers.IO) {
      runCatching {
        val res = appContext.packageManager.getResourcesForApplication(packageName)
        val drawable = ResourcesCompat.getDrawable(res, resId, null) ?: return@withContext null
        val bmp = AndroidIconStorageManager.drawableToScaledBitmap(drawable, ENTRY_THUMBNAIL_PX)
        val imageBitmap = bmp.asImageBitmap()
        thumbnailCache.put(cacheKey, imageBitmap)
        imageBitmap
      }.getOrNull()
    }
  }

  private fun hasAccessibleCatalog(pm: PackageManager, packageName: String): Boolean {
    val res = runCatching { pm.getResourcesForApplication(packageName) }.getOrNull() ?: return false
    if (
      res.getIdentifier("drawable", "xml", packageName) != 0 ||
        res.getIdentifier("appfilter", "xml", packageName) != 0 ||
        res.getIdentifier("drawable", "raw", packageName) != 0 ||
        res.getIdentifier("appfilter", "raw", packageName) != 0
    ) {
      return true
    }
    if (CATALOG_ARRAY_NAMES.any { res.getIdentifier(it, "array", packageName) != 0 }) {
      return true
    }
    val assetList = runCatching { res.assets.list("")?.toSet().orEmpty() }.getOrDefault(emptySet())
    return "drawable.xml" in assetList || "appfilter.xml" in assetList
  }

  private fun resolveDrawableResId(res: Resources, packageName: String, drawableName: String): Int {
    val cleanName = drawableName.substringAfterLast('/').substringBeforeLast('.')
    if (!isUsableDrawableName(cleanName)) return 0
    return runCatching {
      res.getIdentifier(cleanName, "drawable", packageName).takeIf { it != 0 }
        ?: res.getIdentifier(cleanName, "mipmap", packageName)
    }.getOrDefault(0)
  }

  private fun parseResXml(
    res: Resources,
    packageName: String,
    xmlName: String,
    out: MutableSet<String>,
  ) {
    runCatching {
      val xmlId = res.getIdentifier(xmlName, "xml", packageName)
      if (xmlId != 0) {
        res.getXml(xmlId).use { parser ->
          out.addAll(parseDrawableNamesFromXmlPullParser(parser))
        }
      }
    }
  }

  private fun parseAssetXml(res: Resources, assetFileName: String, out: MutableSet<String>) {
    runCatching {
      res.assets.open(assetFileName).use { stream ->
        out.addAll(parseDrawableNamesFromXmlStream(stream))
      }
    }
  }

  private fun parseRawXml(
    res: Resources,
    packageName: String,
    rawName: String,
    out: MutableSet<String>,
  ) {
    runCatching {
      val rawId = res.getIdentifier(rawName, "raw", packageName)
      if (rawId != 0) {
        res.openRawResource(rawId).use { stream ->
          out.addAll(parseDrawableNamesFromXmlStream(stream))
        }
      }
    }
  }

  companion object {
    private const val PACK_ICON_PREVIEW_PX = 96
    private const val ENTRY_THUMBNAIL_PX = 96

    private val ICON_PACK_ACTIONS =
      listOf(
        "org.adw.Activity.THEMES",
        "com.novalauncher.THEME",
        "com.anddoes.launcher.THEME",
        "com.gau.go.launcherex.theme",
        "com.dlto.atom.launcher.THEME",
        "com.lge.launcher2.THEME",
        "com.fede.launcher.THEME_ICONPACK",
        "ginlemon.smartlauncher.THEMES",
        "net.oneplus.launcher.icons.ACTION_PICK_ICON",
        "com.phonemetra.turbo.launcher.icons.ACTION_PICK_ICON",
      )

    private val ICON_PACK_CATEGORIES =
      listOf(
        "com.teslacoilsw.launcher.THEME",
        "com.anddoes.launcher.THEME",
        "com.adw.Activity.THEMES",
        "org.adw.Activity.THEMES",
      )

    private val CATALOG_ARRAY_NAMES = listOf("icon_pack", "theme_iconpack", "appmap")

    internal fun parseDrawableNamesFromXmlPullParser(parser: XmlPullParser): List<String> {
      val names = linkedSetOf<String>()
      var eventType = parser.eventType
      while (eventType != XmlPullParser.END_DOCUMENT) {
        if (eventType == XmlPullParser.START_TAG && parser.name.equals("item", ignoreCase = true)) {
          var drawableAttr: String? = null
          for (i in 0 until parser.attributeCount) {
            if (parser.getAttributeName(i).equals("drawable", ignoreCase = true)) {
              drawableAttr = parser.getAttributeValue(i)
              break
            }
          }
          val trimmed = drawableAttr?.trim().orEmpty()
          if (isUsableDrawableName(trimmed)) {
            names.add(trimmed)
          }
        }
        eventType = parser.next()
      }
      return names.toList()
    }

    fun parseDrawableNamesFromXmlStream(input: InputStream): List<String> =
      runCatching {
        val factory = DocumentBuilderFactory.newInstance()
        runCatching { factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true) }
        runCatching {
          factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
        }
        runCatching {
          factory.setFeature("http://xml.org/sax/features/external-general-entities", false)
        }
        runCatching {
          factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false)
        }
        val document = factory.newDocumentBuilder().parse(input)
        val items = document.getElementsByTagName("item")
        val names = linkedSetOf<String>()
        for (i in 0 until items.length) {
          val node = items.item(i) as? Element ?: continue
          val raw = node.getAttribute("drawable").trim()
          if (isUsableDrawableName(raw)) {
            names.add(raw)
          }
        }
        names.toList()
      }.getOrDefault(emptyList())

    fun isUsableDrawableName(name: String): Boolean {
      if (name.isBlank()) return false
      if (name.equals("null", ignoreCase = true) || name == "@null") return false
      if (name.startsWith("@")) return false
      return true
    }

    fun formatDrawableDisplayName(rawName: String): String {
      val normalized =
        rawName
          .removePrefix("ic_")
          .replace('_', ' ')
          .replace('-', ' ')
          .trim()
      if (normalized.isEmpty()) return rawName
      return normalized
        .split(Regex("\\s+"))
        .filter { it.isNotBlank() }
        .joinToString(" ") { word ->
          word.replaceFirstChar { ch ->
            if (ch.isLowerCase()) ch.titlecase() else ch.toString()
          }
        }
    }
  }
}
