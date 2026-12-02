package com.kabirinvents.kabirlauncher

import android.appwidget.*
import android.content.Context
import android.view.*
import kotlin.math.abs

internal class EditableWidgetHost(context:Context,id:Int):AppWidgetHost(context,id){
 // RemoteViews must use the platform inflater, without the activity AppCompat factory.
 override fun onCreateView(context:Context,appWidgetId:Int,appWidget:AppWidgetProviderInfo?)=EditableWidgetView(context.applicationContext)
}
internal class EditableWidgetView(context:Context):AppWidgetHostView(context){
 var canEdit:()->Boolean={false}
 var startEdit:(Float)->Unit={}
 var moveEdit:(Float,Float)->Unit={_,_->}
 var finishEdit:(Boolean)->Unit={}
 private var active=false
 private var localDownX=0f
 private var downX=0f;private var downY=0f;private var lastX=0f;private var lastY=0f
 private val hold=Runnable{
  if(canEdit()){
   active=true
   val cancel=MotionEvent.obtain(0,android.os.SystemClock.uptimeMillis(),MotionEvent.ACTION_CANCEL,lastX,lastY,0)
   super.dispatchTouchEvent(cancel);cancel.recycle()
   parent?.requestDisallowInterceptTouchEvent(true)
   startEdit(localDownX)
  }
 }
 override fun dispatchTouchEvent(event:MotionEvent):Boolean{
  when(event.actionMasked){
   MotionEvent.ACTION_DOWN->{removeCallbacks(hold);active=false;localDownX=event.x;downX=event.rawX;downY=event.rawY;lastX=event.rawX;lastY=event.rawY;if(canEdit())postDelayed(hold,ViewConfiguration.getLongPressTimeout().toLong())}
   MotionEvent.ACTION_MOVE->{if(active){moveEdit(event.rawX-lastX,event.rawY-lastY);lastX=event.rawX;lastY=event.rawY;return true};if(abs(event.rawX-downX)>ViewConfiguration.get(context).scaledTouchSlop || abs(event.rawY-downY)>ViewConfiguration.get(context).scaledTouchSlop)removeCallbacks(hold)}
   MotionEvent.ACTION_UP,MotionEvent.ACTION_CANCEL->{removeCallbacks(hold);if(active){active=false;finishEdit(event.actionMasked==MotionEvent.ACTION_CANCEL);parent?.requestDisallowInterceptTouchEvent(false);return true}}
  }
  super.dispatchTouchEvent(event)
  return true
 }
 override fun onDetachedFromWindow(){removeCallbacks(hold);if(active){active=false;finishEdit(true)};super.onDetachedFromWindow()}
}
