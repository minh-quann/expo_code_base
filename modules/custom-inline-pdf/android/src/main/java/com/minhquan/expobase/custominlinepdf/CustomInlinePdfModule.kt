package com.minhquan.expobase.custominlinepdf

import expo.modules.kotlin.modules.Module
import expo.modules.kotlin.modules.ModuleDefinition

class CustomInlinePdfModule : Module() {
    override fun definition() = ModuleDefinition {
        Name("CustomInlinePdf")

        View(CustomInlinePdfView::class) {
            Prop("source") { view: CustomInlinePdfView, source: String ->
                view.setSource(source)
            }

            Prop("maxScale") { view: CustomInlinePdfView, maxScale: Float? ->
                if (maxScale != null) {
                    view.setMaxScale(maxScale)
                }
            }

            Events("onLoadProgress", "onLoadComplete", "onError", "onPageSingleTap")
        }
    }
}
