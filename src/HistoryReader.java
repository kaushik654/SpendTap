package in.kaushik.spendtap;
import android.accessibilityservice.*;
import android.content.*;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.*;
import android.view.*;
import android.view.accessibility.*;
import android.widget.*;
import java.util.*;
import org.json.*;

public final class HistoryReader extends AccessibilityService {
 static final String[] apps={"com.rapido.passenger","com.ubercab","com.application.zomato","in.swiggy.android"};
 static final String[] names={"Rapido","Uber","Zomato","Swiggy"};
 static volatile HistoryReader current;
 static volatile String result="[]",hint="";
 int frames;
 final Handler timer=new Handler(Looper.getMainLooper());
 final Set<String> rejected=new HashSet<>();
 final Map<String,JSONObject> found=new LinkedHashMap<>();
 WindowManager wm;
 LinearLayout strip;
 Button action;
 TextView label;
 View dot;
 int app=-1,visits,away;
 long until,lastScan;
 float scale;
 boolean reading,dirty,ocrBusy;
 int session;
 UberOcr uberOcr;

 @Override protected void onServiceConnected(){
  current=this;wm=(WindowManager)getSystemService(WINDOW_SERVICE);
  scale=getResources().getDisplayMetrics().density;
 }
 @Override public void onAccessibilityEvent(AccessibilityEvent e){
  if(app>=0&&apps[app].contentEquals(String.valueOf(e.getPackageName())))dirty=true;
 }
 @Override public void onInterrupt(){stop();}
 @Override public void onDestroy(){stop();if(current==this)current=null;if(uberOcr!=null)uberOcr.close();super.onDestroy();}
 void stop(){
  session++;
  ocrBusy=false;
  timer.removeCallbacksAndMessages(null);
  if(strip!=null&&strip.isAttachedToWindow())wm.removeView(strip);
  strip=null;app=-1;reading=false;found.clear();rejected.clear();
 }
 void finishScan(){
  stop();
  try{startActivity(new Intent(this,SpendTapActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP));}
  catch(Exception ignored){Toast.makeText(this,"Return to SpendTap to review",Toast.LENGTH_LONG).show();}
 }
 private int dp(int value){return Math.round(value*scale);}
 private GradientDrawable pill(int color,int radius,int strokeColor){
  GradientDrawable g=new GradientDrawable();
  g.setColor(color);
  g.setCornerRadius(dp(radius));
  if(strokeColor!=0)g.setStroke(Math.max(1,dp(1)),strokeColor);
  return g;
 }
 private Button stripButton(String text,int fill){
  Button b=new Button(this);
  b.setText(text);
  b.setAllCaps(false);
  b.setTextSize(12.5f);
  b.setTextColor(Color.WHITE);
  b.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
  b.setMinWidth(0);b.setMinimumWidth(0);b.setMinHeight(0);b.setMinimumHeight(0);
  b.setPadding(dp(12),dp(6),dp(12),dp(6));
  b.setStateListAnimator(null);
  b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33ffffff),pill(fill,18,0),pill(0xffffffff,18,0)));
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,dp(34));
  lp.leftMargin=dp(6);
  b.setLayoutParams(lp);
  return b;
 }
 private void setDotActive(boolean active){
  if(dot!=null)dot.setBackground(pill(active?0xff6be29b:0xff8e95b8,4,0));
 }
 void arm(int index){
  stop();app=index;frames=0;lastScan=0;
  hint="Open order history in the selected app and keep a complete receipt visible.";until=SystemClock.elapsedRealtime()+300000;away=0;dirty=true;
  strip=new LinearLayout(this);
  strip.setGravity(Gravity.CENTER_VERTICAL);
  strip.setBackground(pill(0xee1b1f3a,28,0x38ffffff));
  strip.setPadding(dp(12),dp(6),dp(7),dp(6));
  strip.setElevation(dp(10));
  dot=new View(this);
  LinearLayout.LayoutParams dotLp=new LinearLayout.LayoutParams(dp(8),dp(8));
  dotLp.rightMargin=dp(8);
  dot.setLayoutParams(dotLp);
  setDotActive(false);
  label=new TextView(this);label.setTextSize(13);label.setTextColor(0xfff4f3ff);
  label.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
  label.setSingleLine(true);
  label.setPadding(0,0,dp(4),0);
  label.setText(names[app]+" history");
  action=stripButton("Start here",0xff5545d7);
  action.setOnClickListener(v->{
   if(reading){if(found.isEmpty()){Toast.makeText(this,hint,Toast.LENGTH_LONG).show();dirty=true;return;}finishScan();return;}
   reading=true;dirty=true;action.setText("Review");setDotActive(true);
  });
  Button cancel=stripButton("Stop",0x24ffffff);
  cancel.setTextColor(0xffe1e3f5);
  cancel.setOnClickListener(v->stop());
  strip.addView(dot);strip.addView(label);strip.addView(action);strip.addView(cancel);
  timer.postDelayed(tick,500);
 }
 final Runnable tick=new Runnable(){
  @Override public void run(){
   if(app<0)return;
   if(((android.app.KeyguardManager)getSystemService(KEYGUARD_SERVICE)).isDeviceLocked()||SystemClock.elapsedRealtime()>until){stop();return;}
   try{
    AccessibilityNodeInfo root=getRootInActiveWindow();
    boolean match=root!=null&&apps[app].contentEquals(String.valueOf(root.getPackageName()));
    if(!match){
     if(strip.isAttachedToWindow())wm.removeView(strip);
     if(++away>(frames>0?12:60)){stop();return;}
    }else{
     away=0;
     if(!strip.isAttachedToWindow()){
      WindowManager.LayoutParams p=new WindowManager.LayoutParams(-2,-2,WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
       WindowManager.LayoutParams.FLAG_SECURE|WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,PixelFormat.TRANSLUCENT);
      p.gravity=Gravity.TOP|Gravity.CENTER_HORIZONTAL;p.y=(int)(56*scale);
      try{wm.addView(strip,p);}catch(WindowManager.BadTokenException e){
       if(!reading)throw e;
      }
     }
     if(reading&&(dirty||SystemClock.elapsedRealtime()-lastScan>=900)){
      dirty=false;
      lastScan=SystemClock.elapsedRealtime();
      if(Build.VERSION.SDK_INT>=33)clearCache();
      if(!root.refresh()){dirty=true;timer.postDelayed(this,400);return;}
      Receipt.Trips trips=app==1?new Receipt.Trips():null;
      Receipt.Orders orders=app!=1?new Receipt.Orders():null;
      visits=0;walk(root,trips,orders,"root",0);
      List<Receipt.Hit> hits=trips!=null?trips.results():orders.results();
      if(orders!=null){
       rejected.addAll(orders.rejected);
       found.keySet().removeAll(rejected);
      }
      remember(hits);
      if(app==1&&trips.textCount<3&&Build.VERSION.SDK_INT>=34){
       if(!ocrBusy)scanOcr(root.getWindowId());
      }else if(app==3&&orders.statuses==0&&orders.totals==0&&orders.cancelled==0&&visits<25&&Build.VERSION.SDK_INT>=34){
       if(!ocrBusy)scanOcr(root.getWindowId());
      }else{
       hint=found.isEmpty()?(app==0?"Keep each ride's status, date and fare visible. Try scrolling down slightly.":"Keep the delivery status and total visible together. Try scrolling down slightly."):"";
       String info=names[app]+"  "+found.size()+" found";
       if(app==1&&found.isEmpty()){
        if(trips.blockedCount>0){info="Excluded trip";hint="Cancelled and refunded trips are skipped. Scroll to a completed trip.";}
        else if(trips.textCount<3){info="No text available";hint="Open Uber Activity and pause on your trips.";}
        else{info="Show trip date & fare";hint="Scroll Uber Activity so each trip's date and fare are visible.";}
       }else if(orders!=null&&found.isEmpty()){
        if(orders.cancelled>0){info=app==0?"Excluded ride":"Excluded order";hint=app==0?"Cancelled and refunded rides are skipped. Scroll to a completed ride.":"Cancelled and refunded orders are skipped. Scroll to a delivered order.";}
        else if(visits<3){info="No text available";hint="No readable text in this window. Open history and pause."; }
        else if(orders.statuses==0)info=app==0?"Show ride status":"Show delivery status";
        else if(orders.totals==0)info=app==0?"Show ride fare":"Show order total";
        else info=app==0?"Show full ride":"Show full order";
       }
       if(!info.contentEquals(label.getText()))label.setText(info);
      }
     }
    }
   }catch(Exception e){
    hint="The reader could not access the current screen. Reopen history and try again.";
    dirty=true;
    if(strip!=null&&strip.isAttachedToWindow())label.setText("Retrying…");
   }
   timer.postDelayed(this,420);
  }
 };
 void remember(List<Receipt.Hit> hits) throws JSONException {
      for(Receipt.Hit h:hits){
       if(found.size()>=500)break;
       String key=h.date+"|"+h.time+"|"+h.amount;
       if(!rejected.contains(key)&&!found.containsKey(key)){
        JSONObject o=new JSONObject().put("app",app).put("date",h.date).put("time",h.time).put("amount",h.amount);
        found.put(key,o);
       }
      }
      frames++;
      result=new JSONArray(found.values()).toString();

 }
 void scanOcr(int windowId){
  if(uberOcr==null)uberOcr=new UberOcr();
  final int requestSession=session;
  final int targetApp=app;
  ocrBusy=true;
  uberOcr.capture(this,windowId,targetApp,(hits,error,stats)->{
   if(requestSession!=session)return;
   ocrBusy=false;
   if(app!=targetApp||!reading)return;
   if(error!=null){
    hint=error;
    label.setText(found.isEmpty()?names[targetApp]+" scan unavailable":names[targetApp]+"  "+found.size()+" found");
    return;
   }
   try{remember(hits);}catch(JSONException ignored){return;}
   hint=found.isEmpty()?(targetApp==3?"Scroll Swiggy Orders so Delivered status, date and bill total are visible.":"Pause briefly on a trip with a visible date and fare."):"";
   label.setText(names[targetApp]+"  "+found.size()+" found");
  });
 }
 void walk(AccessibilityNodeInfo n,Receipt.Trips trips,Receipt.Orders orders,String path,int depth){
  if(n==null||depth>48||++visits>1000)return;
  if(n.isPassword()||n.isEditable())return;
  if(n.getPackageName()!=null&&!apps[app].contentEquals(n.getPackageName()))return;
  if(n.isVisibleToUser()){
   Rect bounds=new Rect();n.getBoundsInScreen(bounds);
   if(!bounds.isEmpty()){
    int y=(int)(bounds.centerY()/scale);
    CharSequence text=n.getText();
    CharSequence desc=n.getContentDescription();
    if(orders!=null){
     if(text!=null)orders.add(path,text.toString(),y);
     if(desc!=null&&!desc.toString().contentEquals(text==null?"":text))orders.add(path,desc.toString(),y);
    }else{
     int l=(int)(bounds.left/scale),r=(int)(bounds.right/scale),t=(int)(bounds.top/scale),b=(int)(bounds.bottom/scale);
     if(text!=null&&text.length()>0)trips.add(text.toString(),l,r,t,b);
     else if(desc!=null&&desc.length()>0)trips.add(desc.toString(),l,r,t,b);
    }
   }
  }
  for(int i=0;i<n.getChildCount()&&visits<1000;i++)walk(n.getChild(i),trips,orders,path+"/"+i,depth+1);
 }
}