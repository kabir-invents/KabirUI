package com.kabirinvents.kabirlauncher

import android.appwidget.AppWidgetProviderInfo
import android.os.Build
import android.widget.FrameLayout
import android.widget.RemoteViews
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.*
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.*

@Composable internal fun AppWidgetPreview(a:MainActivity,info:AppWidgetProviderInfo,compact:Boolean=false,square:Boolean=false){
 var preview by remember(info.provider){mutableStateOf<ImageBitmap?>(null)}
 var loaded by remember(info.provider){mutableStateOf(false)}
 var layoutFailed by remember(info.provider){mutableStateOf(false)}
 val previewLayout=if(Build.VERSION.SDK_INT>=31 && info.previewLayout!=0)info.previewLayout else info.initialLayout
 LaunchedEffect(info.provider){
  preview=withContext(Dispatchers.IO){runCatching{info.loadPreviewImage(a,a.resources.displayMetrics.densityDpi)?.let{drawable->
   val w=drawable.intrinsicWidth.coerceAtLeast(1);val h=drawable.intrinsicHeight.coerceAtLeast(1);val scale=minOf(1f,640f/w,360f/h)
   drawable.toBitmap((w*scale).toInt().coerceAtLeast(1),(h*scale).toInt().coerceAtLeast(1)).asImageBitmap()
  }}.getOrNull()};loaded=true
 }
 Column{
  Box(Modifier.fillMaxWidth().then(if(square)Modifier.aspectRatio(1f)else Modifier.height(if(compact)112.dp else 160.dp)).clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surface),contentAlignment=Alignment.Center){
   if(preview!=null)Image(preview!!,contentDescription=uiFormat(R.string.widget_preview_accessibility, "label" to info.loadLabel(a.packageManager).toString()),modifier=Modifier.fillMaxSize().padding(10.dp),contentScale=ContentScale.Fit)
   else if(!loaded)CircularProgressIndicator(Modifier.size(24.dp),strokeWidth=2.dp)
   else if(previewLayout!=0 && !layoutFailed)AndroidView(modifier=Modifier.fillMaxSize().padding(10.dp),factory={context->
    object:FrameLayout(context){override fun onInterceptTouchEvent(event:android.view.MotionEvent?)=true}.apply{
     clipChildren=true;clipToPadding=true
     try{addView(RemoteViews(info.provider.packageName,previewLayout).apply(context,this),FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT,FrameLayout.LayoutParams.MATCH_PARENT))}
     catch(_:Exception){layoutFailed=true}
    }
   })
   else Column(horizontalAlignment=Alignment.CenterHorizontally){Text(info.loadLabel(a.packageManager),fontSize=14.sp,color=MaterialTheme.colorScheme.onSurface);Text(uiString(R.string.preview_isn_t_available),fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant,modifier=Modifier.padding(top=6.dp))}
  }
  if(loaded && preview==null && previewLayout!=0 && !layoutFailed)Text(uiString(R.string.preview_available_after_adding),fontSize=10.sp,color=MaterialTheme.colorScheme.onSurfaceVariant,modifier=Modifier.padding(top=5.dp))
 }
}
