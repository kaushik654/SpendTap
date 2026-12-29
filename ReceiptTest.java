package in.kaushik.spendtap;
public class ReceiptTest {
 static void check(String date,String amount,String expected,long price,String time){
  Receipt r=new Receipt();r.accept(date,100);r.accept(amount,118);
  if(r.results().isEmpty())throw new AssertionError(date);
  Receipt.Hit h=r.results().get(0);
  if(!expected.equals(h.date)||price!=h.amount||!time.equals(h.time))throw new AssertionError(h.date+" "+h.amount+" "+h.time);
 }
 static int[] glyph(String[] rows,boolean dark){
  int h=rows.length,w=rows[0].length();
  int[] out=new int[w*h];
  int bg=dark?0xff181818:0xffffffff,fg=dark?0xffffffff:0xff181818;
  for(int y=0;y<h;y++)for(int x=0;x<w;x++)out[y*w+x]=rows[y].charAt(x)=='#'?fg:bg;
  return out;
 }
 public static void main(String[] args){
  check("Mar 5, 2025 5:45 pm","₹1,212.30","2025-03-05",121230,"17:45");
  check("16th September 2024, 10:42 AM","INR 210","2024-09-16",21000,"10:42");
  check("01/12/25","Rs. 96.5","2025-12-01",9650,"");
  check("2025-04-01","₹ 89","2025-04-01",8900,"");
  Receipt r=new Receipt();r.accept("Cancelled 12 Jan 2025 ₹234",88);r.accept("₹42",500);
  if(!r.results().isEmpty())throw new AssertionError();
  r.accept("14 Feb 2025, 12:15 AM ₹214.00",1100);
  r.accept("15 Feb 2025",1310);r.accept("₹ 99.90",1312);
  if(r.results().size()!=2||!r.results().get(0).time.equals("00:15"))throw new AssertionError();
  String footer="Placed on Dec 12, 9:41 am. Total amount: ₹321 rupees.";
  Receipt.Orders orders=new Receipt.Orders();
  orders.add("root/1/0/3","Order status: Delivered",100);
  orders.add("root/1/5",footer,350);
  orders.add("root/2/0/3","Order status: Cancelled",380);
  orders.add("root/2/5","Placed on Dec 12, 8:00 pm. Total bill: ₹991 rupees.",615);
  orders.add("root/3/0/3","Order status: Delivered",628);
  orders.add("root/4/5","Placed on Dec 11, 7:00 pm. Total bill: ₹712 rupees.",750);
  if(orders.results().size()!=1||orders.results().get(0).amount!=32100||!orders.results().get(0).time.equals("09:41"))throw new AssertionError("mixed orders");
  for(String status:new String[]{"Cancelled","Canceled","Order cancelled by you","Not delivered","Refunded","Delivery failed","Pending","Order cancellation","Payment reversed","Couldn’t deliver","Refund initiated","Partially refunded","Refund pending","Order returned","Declined","Incomplete",""}){
   Receipt.Orders bad=new Receipt.Orders();
   bad.add("root/1/0/3",status,50);
   bad.add("root/1/5",footer,320);
   if(!bad.results().isEmpty())throw new AssertionError(status);
  }
  if(orders.rejected.size()!=1)throw new AssertionError("cancelled key");
  orders.add("root/1/6","Partial refund issued",390);
  if(!orders.results().isEmpty())throw new AssertionError("negative status takes priority");
  Receipt.Orders split=new Receipt.Orders();
  split.add("root/0/1","Completed",10);split.add("root/0/2","12 Nov 2025",40);
  split.add("root/0/3/0","₹210.50",300);
  if(split.results().size()!=1||split.results().get(0).amount!=21050)throw new AssertionError("split receipt");
  Receipt.Trips uber=new Receipt.Trips(java.time.LocalDate.of(2026,12,29));
  // Completed trip 1 with stacked month + day (real Uber Activity geometry in dp)
  uber.add("Dec",20,60,158,176);uber.add("24",20,60,176,194);
  uber.add("Home • 5:45 PM",152,332,158,176);
  uber.add("12, Main Road",152,332,178,198);
  uber.add("₹214.50",152,332,200,218);
  uber.add("Rebook",120,170,239,257);
  // Cancelled trip 2 directly below (must be excluded without poisoning trips 1 or 3)
  uber.add("Dec",20,60,302,320);uber.add("22",20,60,320,338);
  uber.add("Work • 10:15 AM",152,332,302,320);
  uber.add("Airport",152,332,322,342);
  uber.add("₹0.00 • Cancelled",152,332,344,362);
  // Completed trip 3 with promo line that should be ignored individually
  uber.add("Dec",20,60,446,464);uber.add("20",20,60,464,482);
  uber.add("Station • 8:05 PM",152,332,446,464);
  uber.add("Save ₹30 with promo",152,332,466,482);
  uber.add("₹189.00",152,332,488,506);
  // Partially scrolled trip at bottom with only day number visible (no month)
  uber.add("18",20,60,590,608);
  uber.add("₹95.00",152,332,630,648);
  java.util.List<Receipt.Hit> uberHits=uber.results();
  if(uberHits.size()!=2||uber.blockedCount!=1)throw new AssertionError("uber count "+uberHits.size()+" blocked "+uber.blockedCount);
  Receipt.Hit u1=uberHits.get(0),u2=uberHits.get(1);
  if(!"2026-12-24".equals(u1.date)||!"17:45".equals(u1.time)||u1.amount!=21450)throw new AssertionError("uber hit 1");
  if(!"2026-12-20".equals(u2.date)||!"20:05".equals(u2.time)||u2.amount!=18900)throw new AssertionError("uber hit 2");
  Receipt.Trips uberYear=new Receipt.Trips(java.time.LocalDate.of(2026,12,29));
  uberYear.add("Dec",20,60,100,118);uberYear.add("24",20,60,118,136);uberYear.add("2025",20,60,136,154);
  uberYear.add("₹310",152,332,140,158);
  if(uberYear.results().size()!=1||!"2025-12-24".equals(uberYear.results().get(0).date))throw new AssertionError("uber year");
  Receipt.Trips uberCancelFee=new Receipt.Trips(java.time.LocalDate.of(2026,12,29));
  uberCancelFee.add("Dec",20,60,100,118);uberCancelFee.add("21",20,60,118,136);
  uberCancelFee.add("₹50.00 • Cancelled",152,332,140,158);
  if(!uberCancelFee.results().isEmpty()||uberCancelFee.blockedCount!=1)throw new AssertionError("uber cancel fee");
  Receipt.Orders billTotal=new Receipt.Orders();
  billTotal.add("root/1/0/3","Order status: Delivered",100);
  billTotal.add("root/1/5","Ordered on Nov 14, 10:01 AM. Bill total : 299",350);
  if(billTotal.results().size()!=1||billTotal.results().get(0).amount!=29900||!billTotal.results().get(0).time.equals("10:01"))throw new AssertionError("bill total");
  Receipt.Orders billTotalRs=new Receipt.Orders();
  billTotalRs.add("root/1/0/3","Order status: Delivered",100);
  billTotalRs.add("root/1/5","Ordered on Nov 14, 10:01 AM. Bill Total : ₹349.50",350);
  if(billTotalRs.results().size()!=1||billTotalRs.results().get(0).amount!=34950)throw new AssertionError("bill total rs");
  Receipt.VisualOrders vo=new Receipt.VisualOrders(java.time.LocalDate.of(2026,12,29));
  // Partially scrolled top card footer (no status header above it)
  vo.add("December 12, 9:41 AM",34,190,100,116);
  vo.add("Bill Total: ₹199",200,320,100,116);
  // Delivered card 1 with split row Bill Total: + ₹299
  vo.add("Restaurant A",80,210,160,178);
  vo.add("Delivered",252,332,162,178);
  vo.add("1 x Biryani",64,200,220,236);
  vo.add("November 14, 10:01 AM",34,200,300,316);
  vo.add("Bill Total :",205,280,300,316);
  vo.add("₹299",282,330,300,316);
  // Cancelled card 2 right below (must be excluded without affecting card 1 or 3)
  vo.add("Restaurant B",80,210,360,378);
  vo.add("Cancelled",252,332,362,378);
  vo.add("November 12, 8:15 PM",34,200,440,456);
  vo.add("Bill Total: ₹500",205,330,440,456);
  // Delivered card 3 with bare amount after Bill total:
  vo.add("Restaurant C",80,210,500,518);
  vo.add("Delivered",252,332,502,518);
  vo.add("December 10, 2:30 PM",34,200,580,596);
  vo.add("Bill total : 349.50",205,330,580,596);
  java.util.List<Receipt.Hit> vHits=vo.results();
  if(vHits.size()!=2||vo.cancelled!=1)throw new AssertionError("visual swiggy "+vHits.size()+" can="+vo.cancelled);
  if(vHits.get(0).amount!=29900||!"10:01".equals(vHits.get(0).time))throw new AssertionError("visual swiggy 1");
  if(vHits.get(1).amount!=34950||!"14:30".equals(vHits.get(1).time))throw new AssertionError("visual swiggy 2");
  String[] rupeeGlyph={
   "            ",
   " ########## ",
   "   ##   ##  ",
   " ########## ",
   "      ###   ",
   "  ######    ",
   "   ###      ",
   "     ###    ",
   "      ###   ",
   "       ###  ",
   "        ### ",
   "            "
  };
  String[] sevenGlyph={
   "            ",
   " ########## ",
   "        ##  ",
   "       ##   ",
   "      ##    ",
   "     ##     ",
   "    ##      ",
   "   ##       ",
   "  ##        ",
   " ##         ",
   " ##         ",
   "            "
  };
  String[] twoGlyph={
   "            ",
   "  ########  ",
   " ##      ## ",
   "         ## ",
   "       ###  ",
   "     ###    ",
   "   ###      ",
   "  ##        ",
   " ##         ",
   " ########## ",
   " ########## ",
   "            "
  };
  if(!Receipt.isRupeeGlyph(glyph(rupeeGlyph,false),12,12))throw new AssertionError("light rupee");
  if(!Receipt.isRupeeGlyph(glyph(rupeeGlyph,true),12,12))throw new AssertionError("dark rupee");
  if(Receipt.isRupeeGlyph(glyph(sevenGlyph,false),12,12))throw new AssertionError("light seven");
  if(Receipt.isRupeeGlyph(glyph(sevenGlyph,true),12,12))throw new AssertionError("dark seven");
  if(Receipt.isRupeeGlyph(glyph(twoGlyph,false),12,12))throw new AssertionError("light two");
  // Rapido structured cards: 4 completed + 1 cancelled in the middle (all within 100 dp of cancelled)
  Receipt.Orders rapido=new Receipt.Orders();
  rapido.add("root/0/3","28 Dec 2026 • 12:06 PM",164);rapido.add("root/0/4","₹48.0 • Completed",185);
  rapido.add("root/2/3","27 Dec 2026 • 12:06 PM",256);rapido.add("root/2/4","₹120.0 • Completed",277);
  rapido.add("root/4/3","26 Dec 2026 • 12:06 PM",348);rapido.add("root/4/4","₹0.0 • Cancelled",369);
  rapido.add("root/6/3","25 Dec 2026 • 12:06 PM",457);rapido.add("root/6/4","₹55.0 • Completed",478);
  rapido.add("root/8/3","24 Dec 2026 • 08:10 PM",549);rapido.add("root/8/4","₹62.0 • Completed",570);
  if(rapido.results().size()!=4||rapido.cancelled!=1)throw new AssertionError("rapido cards "+rapido.results().size());
  // Item total must not collide with Grand total
  Receipt.Orders itemTotal=new Receipt.Orders();
  itemTotal.add("root/1/0","Delivered",100);
  itemTotal.add("root/1/1","01 Dec 2026, 6:04 PM",120);
  itemTotal.add("root/1/2","Item total: ₹180",140);
  itemTotal.add("root/1/3","Grand total: ₹220",160);
  if(itemTotal.results().size()!=1||itemTotal.results().get(0).amount!=22000)throw new AssertionError("item vs grand total");
  // "Today's Special" must not register as a date
  Receipt todays=new Receipt();todays.accept("1 x Today's Special",100);
  if(!todays.dates.isEmpty())throw new AssertionError("today's possessive");
  System.out.println("History, status, Uber stacked-date, Swiggy visual OCR, rupee-glyph, Rapido and Zomato tests passed");
 }
}