package app.tunes.player

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context

/**
 * Widget 1x1: kotak bersudut membulat berisi sampul lagu. Ketuk widget untuk memunculkan tombol putar / jeda
 * di tengah (hilang sendiri setelah beberapa detik). Status dan sampul dibagi dengan [OlyunoWidget];
 * tombolnya mengirim perintah ke penerima yang sama, jadi perilakunya sama dengan widget 4x1.
 */
class OlyunoWidgetSquare : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        OlyunoWidget.refresh(context)
    }
}
