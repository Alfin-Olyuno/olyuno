// #Widget
package app.tunes.player

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context

/** Widget 1x1: kotak bersudut membulat berisi sampul lagu */
class OlyunoWidgetSquare : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        OlyunoWidget.refresh(context)
    }
}
