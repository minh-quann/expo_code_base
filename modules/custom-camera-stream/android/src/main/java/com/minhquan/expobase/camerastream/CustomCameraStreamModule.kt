package com.minhquan.expobase.camerastream

import expo.modules.kotlin.modules.Module
import expo.modules.kotlin.modules.ModuleDefinition

class CustomCameraStreamModule : Module() {
    override fun definition() = ModuleDefinition {
        Name("CustomCameraStream")

        View(CustomCameraStreamView::class) {
            Prop("url") { view: CustomCameraStreamView, url: String ->
                view.setUrl(url)
            }

            Prop("isMuted") { view: CustomCameraStreamView, isMuted: Boolean? ->
                view.setMuted(isMuted ?: true)
            }

            Prop("resizeMode") { view: CustomCameraStreamView, resizeMode: String? ->
                view.setResizeMode(resizeMode ?: "cover")
            }

            Prop("paused") { view: CustomCameraStreamView, paused: Boolean? ->
                view.setPaused(paused ?: false)
            }

            Events(
                "onConnected",
                "onDisconnected",
                "onError",
                "onFirstFrameRendered",
                "onVideoDimensionsChanged"
            )
        }
    }
}
