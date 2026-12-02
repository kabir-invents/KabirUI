package com.kabirinvents.kabirlauncher

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.Settings
import android.os.Build
import androidx.compose.runtime.*
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

@Immutable internal data class SearchFile(val name:String,val uri:String,val mime:String,val path:String)
@Immutable internal data class DeviceSetting(val name:String,val aliases:String,val action:String) {
    fun localizedName(): String = uiText(name)
}
internal val deviceSettings=listOf(
 DeviceSetting("Wi-Fi","wifi wireless internet network",Settings.ACTION_WIFI_SETTINGS),
 DeviceSetting("Bluetooth","bluetooth headphones connect",Settings.ACTION_BLUETOOTH_SETTINGS),
 DeviceSetting("Display","screen brightness wallpaper refresh dark theme",Settings.ACTION_DISPLAY_SETTINGS),
 DeviceSetting("Sound","volume ringtone audio vibration",Settings.ACTION_SOUND_SETTINGS),
 DeviceSetting("Battery","battery power saver charging",Settings.ACTION_BATTERY_SAVER_SETTINGS),
 DeviceSetting("Storage","storage space disk memory",Settings.ACTION_INTERNAL_STORAGE_SETTINGS),
 DeviceSetting("Apps","applications uninstall permissions",Settings.ACTION_APPLICATION_SETTINGS),
 DeviceSetting("Notifications","notification alerts badges",if(Build.VERSION.SDK_INT>=33)Settings.ACTION_ALL_APPS_NOTIFICATION_SETTINGS else Settings.ACTION_SETTINGS),
 DeviceSetting("Accessibility","accessibility font screen reader",Settings.ACTION_ACCESSIBILITY_SETTINGS),
 DeviceSetting("Security","security password lock fingerprint",Settings.ACTION_SECURITY_SETTINGS),
 DeviceSetting("Privacy","privacy permissions dashboard",Settings.ACTION_PRIVACY_SETTINGS),
 DeviceSetting("Location","location gps maps",Settings.ACTION_LOCATION_SOURCE_SETTINGS),
 DeviceSetting("VPN","vpn network tunnel",Settings.ACTION_VPN_SETTINGS),
 DeviceSetting("Date & time","date time clock timezone",Settings.ACTION_DATE_SETTINGS),
 DeviceSetting("Language","language locale region",Settings.ACTION_LOCALE_SETTINGS),
 DeviceSetting("Keyboard","keyboard input typing",Settings.ACTION_INPUT_METHOD_SETTINGS),
 DeviceSetting("Accounts","accounts sync google login",Settings.ACTION_SYNC_SETTINGS),
 DeviceSetting("Default apps","default launcher browser home",Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS),
 DeviceSetting("About phone","about device android version updates",Settings.ACTION_DEVICE_INFO_SETTINGS),
 DeviceSetting("System settings","system settings preferences",Settings.ACTION_SETTINGS)
)
internal object FileSearchIndex {
 var entries by mutableStateOf<List<SearchFile>>(emptyList())
 var loading by mutableStateOf(false)
 var limited by mutableStateOf(false)
 var failedRoots by mutableStateOf(0)
 suspend fun scan(context:Context,roots:List<String>):Triple<List<SearchFile>,Boolean,Int>{
  val output=ArrayList<SearchFile>();val visited=hashSetOf<String>();var failed=0;var limit=false
  for(root in roots){
   val tree=Uri.parse(root)
   try{
    val pending=java.util.ArrayDeque<Pair<String,String>>()
    pending.add(DocumentsContract.getTreeDocumentId(tree) to "")
    var documents=0
    while(pending.isNotEmpty()){
     currentCoroutineContext().ensureActive()
     if(documents>=10000){limit=true;break}
     val (id,parent)=pending.removeFirst()
     val children=DocumentsContract.buildChildDocumentsUriUsingTree(tree,id)
     context.contentResolver.query(children,arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID,DocumentsContract.Document.COLUMN_DISPLAY_NAME,DocumentsContract.Document.COLUMN_MIME_TYPE),null,null,null)?.use{cursor->
      while(cursor.moveToNext()){
       currentCoroutineContext().ensureActive()
       if(++documents>10000){limit=true;break}
       val childId=cursor.getString(0)?:continue;val name=cursor.getString(1)?:continue;val mime=cursor.getString(2)?:"application/octet-stream"
       val document=DocumentsContract.buildDocumentUriUsingTree(tree,childId)
       if(!visited.add(document.toString()))continue
       if(mime==DocumentsContract.Document.MIME_TYPE_DIR)pending.add(childId to "$parent$name/")
       else output.add(SearchFile(name,document.toString(),mime,parent))
      }
     }
    }
   }catch(e:kotlinx.coroutines.CancellationException){throw e}catch(_:Exception){failed++}
  }
  return Triple(output,limit,failed)
 }
}

internal fun matchDeviceSettings(query:String):List<DeviceSetting> {
 val normalized=query.trim().lowercase().removePrefix("open ").removePrefix("settings ").removePrefix("setting ")
 if(normalized.isBlank())return deviceSettings.take(8)
 val direct=when { normalized=="wifi" || normalized.startsWith("wifi ") || normalized.startsWith("wi-fi") -> "Wi-Fi"; normalized.startsWith("bluetooth") -> "Bluetooth"; else -> null }
 if(direct!=null)return deviceSettings.filter{it.name==direct}
 val words=normalized.split(Regex("\\s+")).filter{it.isNotBlank()}
 return deviceSettings.filter{setting->words.all{(setting.name+" "+setting.aliases).lowercase().contains(it)}}.take(8)
}

/** Small, offline arithmetic parser for Quick Search. It never evaluates source code. */
internal object SafeCalculator {
 fun evaluate(input:String):String? = runCatching {
  val parser=Parser(input)
  val value=parser.parse()
  if(!value.isFinite()||kotlin.math.abs(value)>1_000_000_000_000.0)null
  else java.math.BigDecimal.valueOf(if(value==0.0)0.0 else value).stripTrailingZeros().toPlainString()
 }.getOrNull()

 private class Parser(private val source:String) {
  private var index=0
  fun parse():Double {
   if(source.length !in 1..64 || source.any{!it.isDigit() && it !in "+-*/%.() \t"})error("invalid")
   if(source.none{it in "+-*/%"})error("not an expression")
   val result=expression();skipSpace()
   if(index!=source.length)error("invalid")
   return result
  }
  private fun expression():Double {
   var value=term()
   while(true){
    skipSpace()
    value=when {
     consume('+')->value+term()
     consume('-')->value-term()
     else->return value
    }
   }
  }
  private fun term():Double {
   var value=unary()
   while(true){
    skipSpace()
    value=when {
     consume('*')->value*unary()
     consume('/')->value/unary().also{if(it==0.0)error("division by zero")}
     consume('%')->value%unary().also{if(it==0.0)error("division by zero")}
     else->return value
    }
   }
  }
  private fun unary():Double {
   skipSpace()
   return when {
    consume('+')->unary()
    consume('-')->-unary()
    consume('(')->expression().also{skipSpace();if(!consume(')'))error("missing parenthesis")}
    else->number()
   }
  }
  private fun number():Double {
   skipSpace();val start=index;var decimal=false;var digits=0
   while(index<source.length){
    val char=source[index]
    when {
     char.isDigit()->{digits++;index++}
     char=='.'&&!decimal->{decimal=true;index++}
     else->break
    }
   }
   if(digits==0)error("number required")
   return source.substring(start,index).toDouble()
  }
  private fun consume(char:Char):Boolean {if(index<source.length&&source[index]==char){index++;return true};return false}
  private fun skipSpace(){while(index<source.length&&source[index].isWhitespace())index++}
 }
}
