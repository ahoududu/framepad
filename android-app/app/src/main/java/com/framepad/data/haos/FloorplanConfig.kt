package com.framepad.data.haos

data class FloorplanLightElement(
  val name: String,
  val entityId: String,
  val topPct: Float,
  val leftPct: Float,
  val widthPct: Float = 6f,
  val offImageUrl: String = "",
  val onImageUrl: String = ""
)

data class FloorplanConfig(
  val backgroundImageUrl: String,
  val elements: List<FloorplanLightElement>
)

object FloorplanParser {

  /**
   * Parses Home Assistant Lovelace `picture-elements` YAML into a structured [FloorplanConfig].
   */
  fun parse(yamlText: String): FloorplanConfig? {
    if (yamlText.isBlank()) return null
    var bgUrl = ""
    val elements = mutableListOf<FloorplanLightElement>()

    var inElements = false
    var inStateImage = false
    var stateImgIndent = -1
    var inStyle = false
    var styleIndent = -1

    var curName = ""
    var curEntity = ""
    var curOffImg = ""
    var curOnImg = ""
    var curTop: Float? = null
    var curLeft: Float? = null
    var curWidth = 6f

    fun flushCurrent() {
      val top = curTop
      val left = curLeft
      if (curEntity.isNotBlank() && top != null && left != null) {
        elements.add(
          FloorplanLightElement(
            name = curName.ifBlank { curEntity.substringAfter('.') },
            entityId = curEntity.trim(),
            topPct = top.coerceIn(0f, 100f),
            leftPct = left.coerceIn(0f, 100f),
            widthPct = curWidth.coerceIn(2f, 20f),
            offImageUrl = curOffImg.trim(),
            onImageUrl = curOnImg.trim()
          )
        )
      }
      curName = ""
      curEntity = ""
      curOffImg = ""
      curOnImg = ""
      curTop = null
      curLeft = null
      curWidth = 6f
    }

    for (rawLine in yamlText.lineSequence()) {
      val trimmed = rawLine.trim()
      if (trimmed.isEmpty() || trimmed.startsWith("#")) continue
      val indent = rawLine.indexOfFirst { !it.isWhitespace() }.coerceAtLeast(0)

      if (!inElements && indent == 0 && trimmed.startsWith("image:")) {
        bgUrl = unquote(trimmed.substringAfter("image:"))
        continue
      }
      if (indent == 0 && trimmed.startsWith("elements:")) {
        inElements = true
        continue
      }
      if (!inElements) continue

      if (inStyle && indent <= styleIndent) inStyle = false
      if (inStateImage && indent <= stateImgIndent) inStateImage = false

      if (trimmed.startsWith("- ")) {
        flushCurrent()
        inStateImage = false
        inStyle = false
        val afterDash = trimmed.removePrefix("- ").trim()
        if (afterDash.contains(":")) {
          val k = afterDash.substringBefore(':').trim()
          val v = unquote(afterDash.substringAfter(':'))
          when (k) {
            "name" -> curName = v
            "entity" -> curEntity = v
            "image" -> curOffImg = v
          }
        }
        continue
      }

      if (trimmed.startsWith("state_image:")) {
        inStateImage = true
        stateImgIndent = indent
        inStyle = false
        continue
      }
      if (trimmed.startsWith("state_filter:")) {
        inStateImage = false
        inStyle = false
        continue
      }
      if (trimmed.startsWith("style:")) {
        inStyle = true
        styleIndent = indent
        inStateImage = false
        continue
      }
      if (trimmed.startsWith("tap_action:")) {
        inStyle = false
        inStateImage = false
        continue
      }

      val colonIdx = trimmed.indexOf(':')
      if (colonIdx <= 0) continue
      val key = unquote(trimmed.substring(0, colonIdx))
      val value = unquote(trimmed.substring(colonIdx + 1))

      when {
        inStateImage -> {
          if (key.equals("on", ignoreCase = true)) curOnImg = value
          else if (key.equals("off", ignoreCase = true) && curOffImg.isEmpty()) curOffImg = value
        }
        inStyle -> {
          when (key.lowercase()) {
            "top" -> parsePercent(value)?.let { curTop = it }
            "left" -> parsePercent(value)?.let { curLeft = it }
            "width" -> parsePercent(value)?.let { curWidth = it }
          }
        }
        else -> {
          when (key.lowercase()) {
            "name" -> curName = value
            "entity" -> curEntity = value
            "image" -> curOffImg = value
          }
        }
      }
    }
    flushCurrent()

    if (bgUrl.isBlank() && elements.isEmpty()) return null
    return FloorplanConfig(backgroundImageUrl = bgUrl, elements = elements)
  }

  /**
   * Resolves [rawEntityId] against live HAOS [entityStates], automatically falling back
   * to upgraded integration suffixes (e.g. `*_s_2` -> `*_s_2_light` or `*_s_2_2`) when unavailable.
   */
  fun resolveEntityId(rawEntityId: String, entityStates: Map<String, String>): String {
    val exactState = entityStates[rawEntityId]
    if (exactState != null && exactState != "unavailable" && exactState != "unknown") {
      return rawEntityId
    }
    val sibling = entityStates.entries
      .asSequence()
      .filter { (k, v) ->
        k != rawEntityId &&
          (k.startsWith("${rawEntityId}_") || k.startsWith("${rawEntityId}.")) &&
          v != "unavailable" &&
          v != "unknown"
      }
      .map { it.key }
      .sorted()
      .firstOrNull()
    return sibling ?: rawEntityId
  }

  private fun parsePercent(raw: String): Float? =
    raw.trim().removeSuffix("%").trim().toFloatOrNull()

  private fun unquote(raw: String): String =
    raw.trim().removeSurrounding("'").removeSurrounding("\"").trim()
}
