package in.kaushik.spendtap;
import java.time.*;
import java.util.*;
import java.util.regex.*;

final class Receipt {
 static final String MONTH="(jan(?:uary)?|feb(?:ruary)?|mar(?:ch)?|apr(?:il)?|may|jun(?:e)?|jul(?:y)?|aug(?:ust)?|sep(?:t(?:ember)?)?|oct(?:ober)?|nov(?:ember)?|dec(?:ember)?)";
 static final String YEAR="(?:[,\\s\\-]+(20\\d{2}|\\d{2}(?!:|\\s*[ap]m)))?";
 static final Pattern DATE=Pattern.compile("\\b(?:(today|yesterday)(?!['’]s\\b)|(20\\d\\d)-(\\d{1,2})-(\\d{1,2})|(\\d{1,2})[/.\\-](\\d{1,2})[/.\\-](20\\d\\d|\\d\\d)|(\\d{1,2})(?:st|nd|rd|th)?[\\s\\-]+"+MONTH+YEAR+"|"+MONTH+"[\\s\\-]+(\\d{1,2})(?:st|nd|rd|th)?"+YEAR+")\\b",2);
 static final Pattern BLOCKED=Pattern.compile("\\b(?:cancel(?:l?ed|l?ation|l?ing)?|fail(?:ed|ure)|rejected|declined|refund(?:ed|s|ing)?|revers(?:ed|al)|returned|voided|expired|pending|unsuccessful|incomplete|undelivered|unfulfilled|not\\s+(?:delivered|completed|fulfilled)|(?:couldn['’]t|could not|couldnt|unable to)\\s+(?:be\\s+)?deliver(?:ed)?)\\b",2);
 static final Pattern DONE=Pattern.compile("\\b(?:delivered|completed)\\b",2);
 static final Pattern TOTAL=Pattern.compile("(?<!\\bitem\\s)(?<!\\bsub\\s)\\b(?:grand total|total(?:\\s+(?:bill|amount|paid|price|cost|fare))?|amount paid|paid amount|bill total)\\b",2);
 static final Pattern MONEY=Pattern.compile("(?:₹|\\bINR\\b|\\bRs\\.?|\\brupees?\\b)\\s*:?\\s*([0-9]+(?:,[0-9]{2,3})*(?:\\.\\d{1,2})?)(?!\\d|\\.\\d)",2);
 static final Pattern CLOCK=Pattern.compile("\\b(\\d{1,2}):(\\d{2})\\s*(am|pm)?\\b",2);
 static final Pattern SKIP=Pattern.compile("\\b(cancelled|canceled|failed|refunded|rejected|refund|discount|cashback|save|coupon|off)\\b",2);
 static final Pattern ONLY_MONTH=Pattern.compile("^"+MONTH+"$",2);
 static final Pattern ONLY_DAY=Pattern.compile("^(\\d{1,2})(?:st|nd|rd|th)?$",2);
 static final Pattern ONLY_YEAR=Pattern.compile("^(20\\d{2})$");
 static String clean(String value){return value.replace('\u00a0',' ').replace('\u202f',' ').replaceAll("[\\u200b-\\u200f]","").trim();}
 // Distinguishes a misread Indian Rupee glyph (₹) from digits such as '7' or '2'
 // using two geometric properties: >=3 vertical strokes (top bar, second bar,
 // curve/leg) and ink biased toward the bottom-right diagonal leg.
 static boolean isRupeeGlyph(int[] argb,int w,int h){
  if(argb==null||w<6||h<8||argb.length<w*h)return false;
  int[] lum=new int[w*h];
  for(int i=0;i<w*h;i++){
   int p=argb[i];
   lum[i]=(299*((p>>16)&255)+587*((p>>8)&255)+114*(p&255))/1000;
  }
  int borderCount=2*w+Math.max(0,2*(h-2));
  int[] border=new int[borderCount];
  int bi=0;
  for(int x=0;x<w;x++){border[bi++]=lum[x];border[bi++]=lum[(h-1)*w+x];}
  for(int y=1;y<h-1;y++){border[bi++]=lum[y*w];border[bi++]=lum[y*w+w-1];}
  Arrays.sort(border);
  int bg=border[border.length/2];
  int maxDiff=0;
  for(int v:lum){int d=Math.abs(v-bg);if(d>maxDiff)maxDiff=d;}
  if(maxDiff<25)return false;
  int thr=Math.max(25,maxDiff*40/100);
  int x0=w,x1=-1,y0=h,y1=-1;
  boolean[] fg=new boolean[w*h];
  for(int y=0;y<h;y++){
   for(int x=0;x<w;x++){
    if(Math.abs(lum[y*w+x]-bg)>=thr){
     fg[y*w+x]=true;
     if(x<x0)x0=x;if(x>x1)x1=x;if(y<y0)y0=y;if(y>y1)y1=y;
    }
   }
  }
  int gw=x1-x0+1,gh=y1-y0+1;
  if(gw<5||gh<7)return false;
  int colStart=x0+gw/4,colEnd=x0+(gw*65)/100;
  int maxRuns=0;
  for(int x=colStart;x<=colEnd;x++){
   int runs=0;boolean inRun=false;
   for(int y=y0;y<=y1;y++){
    boolean on=fg[y*w+x];
    if(on&&!inRun){runs++;inRun=true;}
    else if(!on)inRun=false;
   }
   if(runs>maxRuns)maxRuns=runs;
  }
  int legTop=y0+(gh*75)/100;
  int midX=x0+gw/2;
  int bl=0,br=0;
  for(int y=legTop;y<=y1;y++){
   for(int x=x0;x<=x1;x++){
    if(!fg[y*w+x])continue;
    if(x<midX)bl++;else br++;
   }
  }
  return maxRuns>=3&&br>bl;
 }
 static int num(String n){return Integer.parseInt(n);}
 static int mon(String s){return "janfebmaraprmayjunjulaugsepoctnovdec".indexOf(s.substring(0,3).toLowerCase(Locale.ROOT))/3+1;}
 static String date(Matcher m,LocalDate today){
  try{
   if(m.group(1)!=null)return today.minusDays(m.group(1).equalsIgnoreCase("today")?0:1).toString();
   if(m.group(2)!=null)return LocalDate.of(num(m.group(2)),num(m.group(3)),num(m.group(4))).toString();
   int d,mo;String y;
   if(m.group(5)!=null){d=num(m.group(5));mo=num(m.group(6));y=m.group(7);}
   else if(m.group(8)!=null){d=num(m.group(8));mo=mon(m.group(9));y=m.group(10);}
   else {mo=mon(m.group(11));d=num(m.group(12));y=m.group(13);}
   int year=y==null?today.getYear():num(y)+(y.length()==2?2000:0);
   LocalDate out=LocalDate.of(year,mo,d);
   if(y==null&&out.isAfter(today))out=out.minusYears(1);
   return out.toString();
  }catch(Exception e){return "";}
 }
 static class Hit {
  int y;String date="",time="";long amount;
  Hit(int y){this.y=y;}
 }
 final List<Hit> dates=new ArrayList<>(),prices=new ArrayList<>(),times=new ArrayList<>();
 final List<Integer> skip=new ArrayList<>();
 void accept(String text,int y){
  String t=text.replace('\u00a0',' ').replace('\u202f',' ').replaceAll("[\\u200b-\\u200f]","").trim();
  if(t.length()>650)return;
  Matcher d=DATE.matcher(t),a=MONEY.matcher(t),c=CLOCK.matcher(t);
  if(BLOCKED.matcher(t).find()||SKIP.matcher(t).find()){skip.add(y);return;}
  if(d.find()){
   Hit h=new Hit(y);h.date=date(d,LocalDate.now());
   if(!h.date.isEmpty()&&!d.find())dates.add(h);
  }
  if(c.find()){
   int hour=num(c.group(1)),min=num(c.group(2));
   if(c.group(3)!=null)hour=hour%12+(c.group(3).equalsIgnoreCase("pm")?12:0);
   if(hour<24&&min<60){Hit h=new Hit(y);h.time=String.format(Locale.ROOT,"%02d:%02d",hour,min);times.add(h);}
  }
  while(a.find())try{
   String raw=a.group(1).replace(",","");
   long paise=new java.math.BigDecimal(raw).movePointRight(2).longValueExact();
   if(paise>0&&paise<=999999999){Hit h=new Hit(y);h.amount=paise;prices.add(h);}
  }catch(Exception ignored){}
 }
 static Hit nearest(List<Hit> list,int y,int max){
  Hit best=null;
  for(Hit h:list){int gap=Math.abs(h.y-y);if(gap<=max){best=h;max=gap;}}
  return best;
 }
 List<Hit> results(){
  List<Hit> out=new ArrayList<>();
  for(Hit h:prices){
   Hit d=nearest(dates,h.y,122);
   if(d==null)continue;
   boolean bad=false;
   for(int y:skip)if(Math.abs(y-h.y)<100||Math.abs(y-d.y)<100)bad=true;
   if(bad)continue;
   Hit time=nearest(times,d.y,46);
   h.date=d.date;h.time=time==null?"":time.time;
   out.add(h);
  }
  return out;
 }

 // The order list has separate accessibility nodes for the header and footer.
 // Keep structural paths and parsed fields for one frame only.
 static final class Orders {
  private final List<Field> fields=new ArrayList<>();
  int statuses,totals,cancelled;
  final Set<String> rejected=new HashSet<>();
  static final class Field {
   String path;
   boolean blocked,done,total;
   Receipt parts=new Receipt();
  }
  void add(String path,String value,int y){
   if(value==null||value.isEmpty())return;
   String text=value.replaceAll("[\\u200b-\\u200f]","").replaceAll("[\\u00a0\\u202f\\s]+"," ").trim();
   Field f=new Field();f.path=path;
   f.blocked=BLOCKED.matcher(text).find();
   f.done=!f.blocked&&DONE.matcher(text).find();
   if(f.blocked)cancelled++;
   if(f.done)statuses++;
   Matcher total=TOTAL.matcher(text);
   f.total=total.find();
   {
    // Ignore food item prices and promotions before the labelled total.
    String amount=f.total?text.substring(total.end()):text;
    if(f.total){
     Matcher suffix=Pattern.compile("(?i)^\\s*[:\\-]?\\s*(?:₹|INR|Rs\\.?)?\\s*([\\d,]+(?:\\.\\d{1,2})?)(?!\\d|\\.\\d)(?:\\s+rupees?)?\\b").matcher(amount);
     if(suffix.find()&&!MONEY.matcher(amount).find())amount="₹"+suffix.group(1);
     f.parts.accept(amount,y);
     Receipt when=new Receipt();
     when.accept(text.substring(0,total.start()),y);
     f.parts.dates.addAll(when.dates);f.parts.times.addAll(when.times);
    }else f.parts.accept(text,y);
   }
   if(!f.parts.prices.isEmpty())totals++;
   if(f.blocked||f.done||!f.parts.prices.isEmpty()||!f.parts.dates.isEmpty()||!f.parts.times.isEmpty())fields.add(f);
  }
  static String parent(String path){
   int i=path.lastIndexOf('/');
   return i<0?"":path.substring(0,i);
  }
  List<Hit> results(){
   Map<String,Hit> accepted=new LinkedHashMap<>();
   for(Field footer:fields){
    if(footer.parts.prices.isEmpty())continue;
    String scope=parent(footer.path);
    for(int depth=0;depth<5&&!scope.isEmpty();depth++,scope=parent(scope)){
     Set<String> dates=new HashSet<>(),times=new HashSet<>(),headers=new HashSet<>();
     Set<Long> prices=new HashSet<>(),labelled=new HashSet<>();
     boolean blocked=false;
     for(Field f:fields){
      if(!f.path.equals(scope)&&!f.path.startsWith(scope+"/"))continue;
      if(f.blocked)blocked=true;
      if(f.done)headers.add(f.path);
      for(Hit d:f.parts.dates)dates.add(d.date);
      for(Hit t:f.parts.times)times.add(t.time);
      for(Hit a:f.parts.prices){prices.add(a.amount);if(f.total)labelled.add(a.amount);}
     }
     if(headers.size()>1||dates.size()>1||times.size()>1)break;
     if(dates.isEmpty()||(!blocked&&headers.isEmpty()))continue;
     Set<Long> choices=labelled.isEmpty()?prices:labelled;
     if(choices.size()!=1)break;
     Hit h=new Hit(0);h.amount=choices.iterator().next();
     h.date=dates.iterator().next();h.time=times.isEmpty()?"":times.iterator().next();
     String key=h.date+"|"+h.time+"|"+h.amount;
     if(blocked)rejected.add(key);else accepted.put(key,h);
     break;
    }
   }
   accepted.keySet().removeAll(rejected);
   return new ArrayList<>(accepted.values());
  }
 }

 // Visual OCR parser for Swiggy past-orders cards when Accessibility hides
 // the node tree via accessibilityDataSensitive. Segments cards by status
 // headers (Delivered / Cancelled / etc.) and extracts date, time and total.
 static final class VisualOrders {
  private static final class Line {
   final String text;
   final int left,top,bottom;
   int centerY(){return (top+bottom)/2;}
   Line(String text,int left,int top,int bottom){
    this.text=text;this.left=left;this.top=top;this.bottom=bottom;
   }
  }
  private final List<Line> raw=new ArrayList<>();
  private final LocalDate today;
  int statuses,totals,cancelled;
  final Set<String> rejected=new HashSet<>();
  VisualOrders(){this(LocalDate.now());}
  VisualOrders(LocalDate today){this.today=today;}
  void add(String value,int left,int right,int top,int bottom){
   if(value==null)return;
   String t=clean(value);
   if(t.isEmpty()||t.length()>650)return;
   raw.add(new Line(t,left,top,bottom));
  }
  private List<Line> mergeRows(){
   List<Line> sorted=new ArrayList<>(raw);
   sorted.sort(Comparator.comparingInt(Line::centerY).thenComparingInt(l->l.left));
   List<Line> merged=new ArrayList<>();
   List<Line> row=new ArrayList<>();
   for(Line line:sorted){
    if(row.isEmpty()||Math.abs(line.centerY()-row.get(0).centerY())<=10){
     row.add(line);
    }else{
     merged.add(joinRow(row));
     row.clear();
     row.add(line);
    }
   }
   if(!row.isEmpty())merged.add(joinRow(row));
   return merged;
  }
  private static Line joinRow(List<Line> row){
   row.sort(Comparator.comparingInt(l->l.left));
   StringBuilder sb=new StringBuilder();
   int left=row.get(0).left,top=row.get(0).top,bottom=row.get(0).bottom;
   for(Line l:row){
    if(sb.length()>0)sb.append(' ');
    sb.append(l.text);
    left=Math.min(left,l.left);top=Math.min(top,l.top);bottom=Math.max(bottom,l.bottom);
   }
   return new Line(sb.toString(),left,top,bottom);
  }
  List<Hit> results(){
   List<Line> lines=mergeRows();
   List<Integer> anchorIdx=new ArrayList<>();
   List<Boolean> anchorBlocked=new ArrayList<>();
   for(int i=0;i<lines.size();i++){
    String t=lines.get(i).text;
    boolean isBlocked=BLOCKED.matcher(t).find();
    boolean isDone=!isBlocked&&DONE.matcher(t).find();
    if(isBlocked||isDone){
     anchorIdx.add(i);
     anchorBlocked.add(isBlocked);
     if(isBlocked)cancelled++;else statuses++;
    }
   }
   Map<String,Hit> accepted=new LinkedHashMap<>();
   for(int a=0;a<anchorIdx.size();a++){
    Line head=lines.get(anchorIdx.get(a));
    boolean isBlocked=anchorBlocked.get(a);
    int bandTop=head.top-24;
    if(a>0)bandTop=Math.max(bandTop,lines.get(anchorIdx.get(a-1)).bottom+4);
    int bandBottom=a+1<anchorIdx.size()?lines.get(anchorIdx.get(a+1)).top-24:head.bottom+320;
    if(bandBottom<head.bottom+16)bandBottom=head.bottom+16;
    Set<String> dates=new HashSet<>(),times=new HashSet<>();
    Set<Long> prices=new HashSet<>(),labelled=new HashSet<>();
    for(Line line:lines){
     int y=line.centerY();
     if(y<bandTop||y>bandBottom)continue;
     String t=line.text;
     Matcher tm=TOTAL.matcher(t);
     if(tm.find()){
      String amount=t.substring(tm.end());
      Matcher suffix=Pattern.compile("(?i)^\\s*[:\\-]?\\s*(?:₹|INR|Rs\\.?)?\\s*([\\d,]+(?:\\.\\d{1,2})?)(?!\\d|\\.\\d)(?:\\s+rupees?)?\\b").matcher(amount);
      if(suffix.find()&&!MONEY.matcher(amount).find())amount="₹"+suffix.group(1);
      Receipt part=new Receipt();
      part.accept(amount,y);
      for(Hit p:part.prices){labelled.add(p.amount);prices.add(p.amount);totals++;}
      Receipt when=new Receipt();
      when.accept(t.substring(0,tm.start()),y);
      for(Hit d:when.dates)dates.add(d.date);
      for(Hit tmh:when.times)times.add(tmh.time);
     }else{
      Receipt part=new Receipt();
      part.accept(t,y);
      for(Hit d:part.dates)dates.add(d.date);
      for(Hit tmh:part.times)times.add(tmh.time);
      for(Hit p:part.prices){prices.add(p.amount);totals++;}
     }
    }
    if(dates.isEmpty())continue;
    Set<Long> choices=labelled.isEmpty()?prices:labelled;
    if(choices.size()!=1)continue;
    // Normalize year relative to today for parsed dates without explicit year already handled by Receipt.accept.
    Hit h=new Hit(0);
    h.date=dates.iterator().next();
    h.time=times.size()==1?times.iterator().next():"";
    h.amount=choices.iterator().next();
    String key=h.date+"|"+h.time+"|"+h.amount;
    if(isBlocked)rejected.add(key);else accepted.put(key,h);
   }
   accepted.keySet().removeAll(rejected);
   return new ArrayList<>(accepted.values());
  }
 }

 // Uber Activity shows each trip's month and day as two vertically stacked
 // elements next to the trip summary column, without a single card wrapper.
 static final class Trips {
  private static final class Box {
   final String text;
   final int left,right,top,bottom;
   int centerY(){return (top+bottom)/2;}
   Box(String text,int left,int right,int top,int bottom){
    this.text=text;this.left=left;this.right=right;this.top=top;this.bottom=bottom;
   }
  }
  private static final class DateBadge {
   final String date;
   final int top,bottom,left,right;
   DateBadge(String date,int left,int right,int top,int bottom){
    this.date=date;this.left=left;this.right=right;this.top=top;this.bottom=bottom;
   }
  }
  private final List<Box> boxes=new ArrayList<>();
  private final LocalDate today;
  int textCount,blockedCount;
  Trips(){this(LocalDate.now());}
  Trips(LocalDate today){this.today=today;}
  void add(String value,int left,int right,int top,int bottom){
   if(value==null)return;
   String t=clean(value);
   if(t.isEmpty()||t.length()>650)return;
   textCount++;
   boxes.add(new Box(t,left,right,top,bottom));
  }
  private static boolean sameColumn(Box a,Box b){
   if(Math.min(a.right,b.right)>Math.max(a.left,b.left))return true;
   int ca=(a.left+a.right)/2,cb=(b.left+b.right)/2;
   return Math.abs(ca-cb)<=40;
  }
  private static boolean stacked(Box upper,Box lower){
   return sameColumn(upper,lower)&&lower.top>=upper.top-4&&lower.top-upper.bottom<=24;
  }
  private String parseMonthDay(String monthText,String dayText,String yearText){
   String combined=yearText==null?monthText+" "+dayText:monthText+" "+dayText+" "+yearText;
   Matcher m=DATE.matcher(combined);
   return m.find()?date(m,today):"";
  }
  List<Hit> results(){
   List<DateBadge> badges=new ArrayList<>();
   Set<Integer> used=new HashSet<>();
   for(int i=0;i<boxes.size();i++){
    if(used.contains(i))continue;
    Box a=boxes.get(i);
    Matcher mMonth=ONLY_MONTH.matcher(a.text);
    Matcher mDay=ONLY_DAY.matcher(a.text);
    if(mMonth.matches()||mDay.matches()){
     int partner=-1,bestGap=Integer.MAX_VALUE;
     for(int j=0;j<boxes.size();j++){
      if(i==j||used.contains(j))continue;
      Box b=boxes.get(j);
      boolean pair=mMonth.matches()?ONLY_DAY.matcher(b.text).matches():ONLY_MONTH.matcher(b.text).matches();
      if(!pair)continue;
      if(!stacked(a,b))continue;
      int gap=Math.max(0,b.top-a.bottom);
      if(gap<bestGap){bestGap=gap;partner=j;}
     }
     if(partner>=0){
      Box b=boxes.get(partner);
      String monthText=mMonth.matches()?a.text:b.text;
      String dayText=mMonth.matches()?b.text:a.text;
      int yearIdx=-1,yearGap=Integer.MAX_VALUE;
      String yearText=null;
      for(int k=0;k<boxes.size();k++){
       if(k==i||k==partner||used.contains(k))continue;
       Box c=boxes.get(k);
       if(!ONLY_YEAR.matcher(c.text).matches()||!stacked(b,c))continue;
       int gap=Math.max(0,c.top-b.bottom);
       if(gap<yearGap){yearGap=gap;yearIdx=k;yearText=c.text;}
      }
      String iso=parseMonthDay(monthText,dayText,yearText);
      if(!iso.isEmpty()){
       used.add(i);used.add(partner);
       int bottom=b.bottom;
       if(yearIdx>=0){used.add(yearIdx);bottom=boxes.get(yearIdx).bottom;}
       badges.add(new DateBadge(iso,Math.min(a.left,b.left),Math.max(a.right,b.right),Math.min(a.top,b.top),bottom));
       continue;
      }
     }
    }
    Matcher full=DATE.matcher(a.text);
    if(full.find()){
     String iso=date(full,today);
     if(!iso.isEmpty()&&!full.find()){
      used.add(i);
      badges.add(new DateBadge(iso,a.left,a.right,a.top,a.bottom));
     }
    }
   }
   badges.sort(Comparator.comparingInt(b->b.top));
   List<Hit> out=new ArrayList<>();
   Map<String,Hit> unique=new LinkedHashMap<>();
   for(int i=0;i<badges.size();i++){
    DateBadge badge=badges.get(i);
    int bandTop=badge.top-16;
    if(i>0)bandTop=Math.max(bandTop,(badges.get(i-1).bottom+badge.top)/2);
    int bandBottom=i+1<badges.size()?badges.get(i+1).top-8:badge.bottom+115;
    if(bandBottom<badge.bottom+16)bandBottom=badge.bottom+16;
    boolean blocked=false;
    List<Hit> prices=new ArrayList<>(),times=new ArrayList<>();
    for(Box box:boxes){
     int y=box.centerY();
     if(y<bandTop||y>bandBottom)continue;
     if(BLOCKED.matcher(box.text).find()){blocked=true;continue;}
     if(SKIP.matcher(box.text).find())continue;
     Matcher c=CLOCK.matcher(box.text);
     if(c.find()){
      int hour=num(c.group(1)),min=num(c.group(2));
      if(c.group(3)!=null)hour=hour%12+(c.group(3).equalsIgnoreCase("pm")?12:0);
      if(hour<24&&min<60){Hit h=new Hit(y);h.time=String.format(Locale.ROOT,"%02d:%02d",hour,min);times.add(h);}
     }
     Matcher a=MONEY.matcher(box.text);
     while(a.find())try{
      String raw=a.group(1).replace(",","");
      long paise=new java.math.BigDecimal(raw).movePointRight(2).longValueExact();
      if(paise>0&&paise<=999999999){Hit h=new Hit(y);h.amount=paise;prices.add(h);}
     }catch(Exception ignored){}
    }
    if(blocked){blockedCount++;continue;}
    if(prices.size()!=1)continue;
    Hit h=prices.get(0);
    h.date=badge.date;
    Hit time=nearest(times,(badge.top+badge.bottom)/2,90);
    h.time=time==null?"":time.time;
    String key=h.date+"|"+h.time+"|"+h.amount;
    unique.put(key,h);
   }
   out.addAll(unique.values());
   return out;
  }
 }
}