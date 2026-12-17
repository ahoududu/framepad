package com.framepad.data.haos

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

data class HaosControlEntity(
  val entityId: String,
  val friendlyName: String,
  val domain: String,
  val state: String,
  val extraLabel: String? = null,
  val brightnessPct: Int? = null,
  val targetTempC: Double? = null
) {
  val isActive: Boolean
    get() = state.equals("on", true) || state.equals("heat", true) || state.equals("cool", true) || state.equals("auto", true)
}

data class HaosOverview(
  val indoorTempC: String? = null,
  val indoorHumidityPct: String? = null,
  val isOccupied: Boolean? = null,
  val chargerSwitchState: String? = null,
  val controls: List<HaosControlEntity> = emptyList(),
  val allControllable: List<HaosControlEntity> = emptyList(),
  val totalEntityCount: Int = 0
)

@Serializable
internal data class HaosIncomingMessage(
  val type: String = "",
  val id: Int? = null,
  val success: Boolean? = null,
  val result: JsonElement? = null,
  val event: HaosEventDto? = null
)

@Serializable
internal data class HaosEventDto(
  @SerialName("event_type") val eventType: String = "",
  val data: HaosStateChangedDataDto? = null
)

@Serializable
internal data class HaosStateChangedDataDto(
  @SerialName("entity_id") val entityId: String = "",
  @SerialName("new_state") val newState: HaosStateDto? = null
)

@Serializable
internal data class HaosStateDto(
  @SerialName("entity_id") val entityId: String = "",
  val state: String = "",
  val attributes: JsonObject? = null
)
