package com.kabirinvents.kabirlauncher

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Preserves retired widget content in backups. */
internal object PocketWidgetLibrary {
    const val BACKUP_KEY="collection_widget_library_v1"
    fun parse(raw:String):JSONObject {
        require(raw.length<=2*1024*1024){"The widget library is too large."}
        val root=JSONObject(raw)
        require(root.keys().asSequence().all{it in KabirUiFeatureModules.retiredCollectionWidgetKinds}){"Unknown widget library."}
        root.keys().forEach{kind->
            val rows=root.getJSONArray(kind)
            require(rows.length()<=300){"Too many saved widget entries."}
            val ids=mutableSetOf<String>()
            repeat(rows.length()){index->
                val row=rows.getJSONObject(index)
                val id=row.getString("id")
                require(id.isNotBlank()&&id.length<=120&&ids.add(id)){"A widget entry has an invalid identifier."}
                require(row.getString("title").length<=80&&row.optString("body").length<=2000){"A widget entry is too long."}
                require(row.optLong("target",0)>=0&&row.optInt("streak",0)>=0){"A widget date or streak is invalid."}
                val apps=row.optJSONArray("apps")?:JSONArray()
                require(apps.length()<=128&&(0 until apps.length()).all{apps.getString(it).length<=512}){"An app group is invalid."}
                if(kind=="link_board")require(runCatching{java.net.URI(row.getString("body").substringBefore('\n')).scheme in setOf("http","https")}.getOrDefault(false)){"A saved link is invalid."}
            }
        }
        return root
    }
    fun export(context:Context):String {
        val prefs=context.getSharedPreferences("kabir_pocket_apps_v1",0)
        return parse(JSONObject().apply{KabirUiFeatureModules.retiredCollectionWidgetKinds.forEach{put(it,JSONArray(prefs.getString(it,"[]")?:"[]"))}}.toString()).toString()
    }
    fun restore(context:Context,raw:String?){
        if(raw==null)return
        val root=parse(raw)
        val edit=context.getSharedPreferences("kabir_pocket_apps_v1",0).edit()
        root.keys().forEach{kind->edit.putString(kind,root.getJSONArray(kind).toString())}
        edit.apply()
    }
}
