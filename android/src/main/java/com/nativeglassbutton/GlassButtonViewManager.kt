package com.nativeglassbutton

import com.facebook.react.bridge.Arguments
import com.facebook.react.bridge.ReactContext
import com.facebook.react.bridge.ReadableArray
import com.facebook.react.bridge.WritableMap
import com.facebook.react.module.annotations.ReactModule
import com.facebook.react.uimanager.SimpleViewManager
import com.facebook.react.uimanager.ThemedReactContext
import com.facebook.react.uimanager.UIManagerHelper
import com.facebook.react.uimanager.annotations.ReactProp
import com.facebook.react.uimanager.events.Event
import com.nativeliquidglass.GlassMenu
import com.nativeliquidglass.GlassRenderer

@ReactModule(name = GlassButtonViewManager.NAME)
class GlassButtonViewManager : SimpleViewManager<GlassButtonView>() {
  override fun getName() = NAME

  override fun createViewInstance(context: ThemedReactContext): GlassButtonView {
    val view = GlassButtonView(context)
    view.onPress = { emit(view, "topGlassPress", Arguments.createMap()) }
    view.onMenuSelect = { id -> emit(view, "topGlassMenuSelect", Arguments.createMap().apply { putString("id", id) }) }
    view.onContentSize = { w, h ->
      emit(view, "topGlassContentSize", Arguments.createMap().apply {
        putDouble("width", w.toDouble())
        putDouble("height", h.toDouble())
      })
    }
    return view
  }

  override fun getExportedCustomDirectEventTypeConstants(): MutableMap<String, Any> =
      mutableMapOf(
          "topGlassPress" to mutableMapOf("registrationName" to "onGlassPress"),
          "topGlassMenuSelect" to mutableMapOf("registrationName" to "onGlassMenuSelect"),
          "topGlassContentSize" to mutableMapOf("registrationName" to "onGlassContentSize"),
      )

  override fun onAfterUpdateTransaction(view: GlassButtonView) {
    super.onAfterUpdateTransaction(view)
    view.reportContentSize()
  }

  @ReactProp(name = "systemImage")
  fun setSystemImage(view: GlassButtonView, value: String?) { view.systemImage = value }

  @ReactProp(name = "title")
  fun setTitle(view: GlassButtonView, value: String?) { view.title = value }

  @ReactProp(name = "variant")
  fun setVariant(view: GlassButtonView, value: String?) { view.prominent = value == "prominent" }

  @ReactProp(name = "tintColor", customType = "Color")
  fun setTintColor(view: GlassButtonView, value: Int?) { view.tint = value }

  @ReactProp(name = "foregroundColor", customType = "Color")
  fun setForegroundColor(view: GlassButtonView, value: Int?) { view.foreground = value }

  @ReactProp(name = "label")
  fun setLabel(view: GlassButtonView, value: String?) { view.label = value }

  @ReactProp(name = "colorScheme")
  fun setColorScheme(view: GlassButtonView, value: String?) {
    view.glassRenderer.scheme =
        when (value) {
          "light" -> GlassRenderer.Scheme.LIGHT
          "dark" -> GlassRenderer.Scheme.DARK
          else -> GlassRenderer.Scheme.SYSTEM
        }
  }

  @ReactProp(name = "disabled")
  fun setDisabled(view: GlassButtonView, value: Boolean) { view.disabled = value }

  @ReactProp(name = "loading")
  fun setLoading(view: GlassButtonView, value: Boolean) { view.loading = value }

  @ReactProp(name = "menuItems")
  fun setMenuItems(view: GlassButtonView, value: ReadableArray?) {
    val items = ArrayList<GlassMenu.Item>()
    if (value != null) {
      for (i in 0 until value.size()) {
        val m = value.getMap(i) ?: continue
        items.add(
            GlassMenu.Item(
                id = if (m.hasKey("id")) m.getString("id") ?: "" else "",
                title = if (m.hasKey("title")) m.getString("title") ?: "" else "",
                systemImage = if (m.hasKey("systemImage") && !m.isNull("systemImage")) m.getString("systemImage") else null,
                destructive = m.hasKey("destructive") && !m.isNull("destructive") && m.getBoolean("destructive"),
            ))
      }
    }
    view.menuItems = items
  }

  private fun emit(view: GlassButtonView, name: String, payload: WritableMap) {
    val ctx = view.context as? ReactContext ?: return
    val surfaceId = UIManagerHelper.getSurfaceId(view)
    UIManagerHelper.getEventDispatcherForReactTag(ctx, view.id)
        ?.dispatchEvent(GlassButtonEvent(surfaceId, view.id, name, payload))
  }

  companion object {
    const val NAME = "NativeGlassButton"
  }
}

private class GlassButtonEvent(surfaceId: Int, viewTag: Int, private val name: String, private val payload: WritableMap) :
    Event<GlassButtonEvent>(surfaceId, viewTag) {
  override fun getEventName() = name
  override fun getEventData(): WritableMap = payload
  // Content-size events can coalesce; presses and selections must not.
  override fun canCoalesce() = name == "topGlassContentSize"
}
