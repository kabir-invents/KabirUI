package com.kabirinvents.kabirlauncher

import android.content.*
import android.content.pm.PackageManager
import android.content.res.Resources
import android.graphics.*
import android.graphics.drawable.*
import android.util.Xml
import androidx.core.content.res.ResourcesCompat
import org.xmlpull.v1.XmlPullParser
import java.util.concurrent.ConcurrentHashMap

internal data class InstalledIconPack(val packageName:String,val label:String)
internal object IconPacks {
 private val actions=listOf("org.adw.launcher.THEMES","com.gau.go.launcherex.theme","com.novalauncher.THEME","com.teslacoilsw.launcher.THEME","com.anddoes.launcher.THEME","net.oneplus.launcher.icons.ACTION_PICK_ICON")
 private data class Pack(val resources:Resources,val mappings:Map<String,String>,val calendars:Map<String,String>,val backs:List<String>,val mask:String?,val upon:String?,val scale:Float)
 private val cache=ConcurrentHashMap<String,Pack>()
 fun invalidate(){cache.clear()}
 fun installed(context:Context):List<InstalledIconPack>{
  val pm=context.packageManager
  val candidates=linkedSetOf<String>()
  actions.forEach{action->pm.queryIntentActivities(Intent(action),PackageManager.MATCH_ALL).forEach{candidates.add(it.activityInfo.packageName)}}
  pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),0).forEach{candidates.add(it.activityInfo.packageName)}
  return candidates.mapNotNull{pkg->runCatching{
   val resources=pm.getResourcesForApplication(pkg)
   val hasXml=resources.getIdentifier("appfilter","xml",pkg)!=0
   val hasAsset=resources.assets.list("")?.contains("appfilter.xml")==true
   if(!hasXml && !hasAsset)return@runCatching null
   InstalledIconPack(pkg,pm.getApplicationLabel(pm.getApplicationInfo(pkg,0)).toString())
  }.getOrNull()}.sortedBy{it.label.lowercase()}
 }
 // Icon-pack XML names and drawables live in other APKs, so resource IDs must be resolved at runtime.
 private fun read(context:Context,pkg:String):Pack?=runCatching{
  val resources=context.packageManager.getResourcesForApplication(pkg)
  val id=resources.getIdentifier("appfilter","xml",pkg)
  val input=if(id==0)resources.assets.open("appfilter.xml") else null
  val parser:XmlPullParser=if(id!=0)resources.getXml(id) else Xml.newPullParser().apply{setInput(input,"UTF-8")}
  val items=mutableMapOf<String,String>();val calendars=mutableMapOf<String,String>();val backs=mutableListOf<String>()
  var mask:String?=null;var upon:String?=null;var scale=.8f
  try{
   var event=parser.eventType
   while(event!=XmlPullParser.END_DOCUMENT){
    if(event==XmlPullParser.START_TAG){
     fun attr(name:String)=parser.getAttributeValue(null,name)
     fun component():String?=attr("component")?.removePrefix("ComponentInfo{")?.removeSuffix("}")?.let{ComponentName.unflattenFromString(it)?.flattenToString()}
     when(parser.name){
      "item"->{val cn=component();val drawable=attr("drawable");if(cn!=null && drawable!=null)items[cn]=drawable}
      "calendar"->{val cn=component();val prefix=attr("prefix");if(cn!=null && prefix!=null)calendars[cn]=prefix}
      "iconback"->for(n in 0 until parser.attributeCount)if(parser.getAttributeName(n).startsWith("img"))backs.add(parser.getAttributeValue(n))
      "iconmask"->mask=attr("img1")
      "iconupon"->upon=attr("img1")
      "scale"->scale=attr("factor")?.toFloatOrNull()?.coerceIn(.3f,1.2f)?:.8f
     }
    };event=parser.next()
   }
  }finally{input?.close();(parser as? android.content.res.XmlResourceParser)?.close()}
  Pack(resources,items,calendars,backs,mask,upon,scale)
 }.getOrNull()
 fun drawable(context:Context,pkg:String,key:String,original:Drawable):Drawable?{
  if(pkg.isBlank())return null
  val pack=cache[pkg]?:synchronized(cache){cache[pkg]?:read(context,pkg)?.also{cache[pkg]=it}}?:return null
  fun resource(name:String?):Drawable?=name?.let{val id=pack.resources.getIdentifier(it,"drawable",pkg);if(id==0)null else runCatching{ResourcesCompat.getDrawable(pack.resources,id,null)}.getOrNull()}
  val cn=ComponentName.unflattenFromString(key)?.flattenToString()?:key
  val calendar=pack.calendars[cn]?.let{it+java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_MONTH)}
  resource(calendar)?.let{return it}
  resource(pack.mappings[cn])?.let{return it}
  if(pack.backs.isEmpty() && pack.mask==null && pack.upon==null)return null
  val side=192;val output=Bitmap.createBitmap(side,side,Bitmap.Config.ARGB_8888);val canvas=Canvas(output)
  fun draw(drawable:Drawable?,target:Canvas,inset:Int=0){drawable?.setBounds(inset,inset,side-inset,side-inset);drawable?.draw(target)}
  if(pack.backs.isNotEmpty())draw(resource(pack.backs[(cn.hashCode() and Int.MAX_VALUE)%pack.backs.size]),canvas)
  val foreground=Bitmap.createBitmap(side,side,Bitmap.Config.ARGB_8888);val fgCanvas=Canvas(foreground)
  draw(original,fgCanvas,((1-pack.scale)*side/2).toInt())
  resource(pack.mask)?.let{mask->val bitmap=Bitmap.createBitmap(side,side,Bitmap.Config.ARGB_8888);draw(mask,Canvas(bitmap));fgCanvas.drawBitmap(bitmap,0f,0f,Paint(Paint.ANTI_ALIAS_FLAG).apply{xfermode=PorterDuffXfermode(PorterDuff.Mode.DST_OUT)})}
  canvas.drawBitmap(foreground,0f,0f,null);draw(resource(pack.upon),canvas)
  return BitmapDrawable(context.resources,output)
 }
}
