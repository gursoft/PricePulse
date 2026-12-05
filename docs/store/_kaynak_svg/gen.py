# -*- coding: utf-8 -*-
import os, subprocess
from xml.sax.saxutils import escape as E

OUT = "/home/claude/PricePulse_Store"
V, T, INK, SUB, CARD = "#5B3DF5", "#00C2A8", "#1F1B3A", "#6B6788", "#EAE6F4"
GREEN, RED = "#16A34A", "#DC2626"
FONT = "Helvetica, Arial, 'DejaVu Sans', sans-serif"

def R(x,y,w,h,r,fill,stroke=None,sw=2):
    s = f'<rect x="{x}" y="{y}" width="{w}" height="{h}" rx="{r}" fill="{fill}"'
    if stroke: s += f' stroke="{stroke}" stroke-width="{sw}"'
    return s + '/>'
def TX(x,y,s,size,fill,w=400,anchor="start",extra=""):
    return f'<text x="{x}" y="{y}" font-family="{FONT}" font-size="{size}" font-weight="{w}" fill="{fill}" text-anchor="{anchor}" {extra}>{E(s)}</text>'

LANG = {
 "tr": dict(
  tag="Fiyat düştü mü? Biz takip ederiz.",
  caps=[("Tüm takipleriniz","tek listede"),("URL ekleyin, hedef","fiyatı belirleyin"),("Detaylı istatistik","ve fiyat grafiği"),("Hedefe ulaşınca","anında haber alın")],
  items=[("Kablosuz Kulaklık","magaza-ornek.com","2.299,00 ₺","▼ 200,00 ₺",GREEN,"#E8590C","K"),
         ("Akıllı Saat 44 mm","teknoloji-ornek.com","7.849,00 ₺","▼ 650,00 ₺",GREEN,"#1C7ED6","A"),
         ("Lazer Yazıcı Wi-Fi","ofis-ornek.com","5.649,00 ₺","",GREEN,"#2F9E44","L"),
         ("Robot Süpürge","ev-ornek.com","11.990,00 ₺","▲ 400,00 ₺",RED,"#AE3EC9","R"),
         ("Kamp Çadırı 4 Kişilik","outdoor-ornek.com","3.150,00 ₺","▼ 275,00 ₺",GREEN,"#F08C00","K"),
         ("Mekanik Klavye","oyun-ornek.com","1.899,00 ₺","",GREEN,"#0CA678","M")],
  status="1 saatte bir • 16.11 09:12",
  list_title="PricePulse", add_title="Ürün / İlan Ekle", url_lbl="Ürün / ilan URL'si",
  url="magaza-ornek.com/urun/kablosuz-kulaklik",
  find="Fiyatı Bul", mark="Elle İşaretle", found="Fiyat otomatik bulundu", det="Algılanan fiyat",
  name_lbl="Başlık", name="Kablosuz Kulaklık", freq="Kontrol sıklığı",
  chips=["Dakikada bir","Saatte bir","Günde kaç kez"], hours="Kaç saatte bir", hours_v="2",
  rng="Hedef fiyat aralığı", mn="En az (₺)", mx="En çok (₺)", mn_v="2.000,00", mx_v="2.500,00",
  drop="Her fiyat düşüşünde bildir", start="Takibi Başlat",
  det_title="Ayrıntılar", check="Şimdi kontrol et", open="Siteyi aç",
  st=[("En düşük","2.299,00 ₺","15.11 18:20"),("En yüksek","2.749,00 ₺","02.11 10:05"),("Ortalama","2.540,00 ₺","zaman ağırlıklı"),("Fiyat değişimi","7 kez","42 kontrol")],
  chart="Fiyat grafiği",
  notif_app="PricePulse • şimdi", n1t="Hedef fiyata ulaştı!", n1="Kablosuz Kulaklık\nŞimdi: 2.299,00 ₺ (hedef: 2.000,00 ₺ – 2.500,00 ₺)",
  n2t="Fiyat düştü", n2="Akıllı Saat 44 mm\n8.499,00 ₺ → 7.849,00 ₺",
  feat=["Fiyat düştü mü?","Biz takip ederiz."]),
 "en": dict(
  tag="Did the price drop? We'll watch it for you.",
  caps=[("All your tracked","prices in one list"),("Add a URL, set","your target price"),("Detailed stats","and price chart"),("Get notified the","moment it hits")],
  items=[("Wireless Headphones","shop-example.com","₺2,299.00","▼ ₺200.00",GREEN,"#E8590C","W"),
         ("Smart Watch 44 mm","tech-example.com","₺7,849.00","▼ ₺650.00",GREEN,"#1C7ED6","S"),
         ("Laser Printer Wi-Fi","office-example.com","₺5,649.00","",GREEN,"#2F9E44","L"),
         ("Robot Vacuum","home-example.com","₺11,990.00","▲ ₺400.00",RED,"#AE3EC9","R"),
         ("4-Person Camping Tent","outdoor-example.com","₺3,150.00","▼ ₺275.00",GREEN,"#F08C00","C"),
         ("Mechanical Keyboard","gaming-example.com","₺1,899.00","",GREEN,"#0CA678","M")],
  status="Every hour • 16.11 09:12",
  list_title="PricePulse", add_title="Add product / listing", url_lbl="Product / listing URL",
  url="shop-example.com/item/wireless-headphones",
  find="Find price", mark="Mark manually", found="Price found automatically", det="Detected price",
  name_lbl="Title", name="Wireless Headphones", freq="Check frequency",
  chips=["Every N minutes","Every N hours","Times per day"], hours="Every how many hours", hours_v="2",
  rng="Target price range", mn="Min (₺)", mx="Max (₺)", mn_v="2,000.00", mx_v="2,500.00",
  drop="Notify on every price drop", start="Start tracking",
  det_title="Details", check="Check now", open="Open site",
  st=[("Lowest","₺2,299.00","15.11 18:20"),("Highest","₺2,749.00","02.11 10:05"),("Average","₺2,540.00","time-weighted"),("Price changes","7 times","42 checks")],
  chart="Price chart",
  notif_app="PricePulse • now", n1t="Target price reached!", n1="Wireless Headphones\nNow: ₺2,299.00 (target: ₺2,000.00 – ₺2,500.00)",
  n2t="Price dropped", n2="Smart Watch 44 mm\n₺8,499.00 → ₺7,849.00",
  feat=["Did the price drop?","We'll watch it."]),
}

def appbar(title, w=820):
    return R(0,0,w,120,0,V) + TX(34,76,title,40,"#fff",700)

def tag_logo(x, y, s, body="#fff", pulse=V):
    # 56x32 tag (source coords 26..82 x 38..70) scaled by s
    return (f'<g transform="translate({x},{y}) scale({s}) translate(-26,-38)">'
            f'<path fill="{body}" fill-rule="evenodd" d="M26,54 L40,38 H78 Q82,38 82,42 V66 Q82,70 78,70 H40 Z M34.5,54 a3.5,3.5 0 1,0 7,0 a3.5,3.5 0 1,0 -7,0 Z"/>'
            f'<path d="M46,54 H54 L58,43 L64,63 L68,54 H77" fill="none" stroke="{pulse}" stroke-width="3.6" stroke-linecap="round" stroke-linejoin="round"/></g>')

def screen_list(L):
    g = [R(0,0,820,1800,0,"#FFFBFF"), appbar(L["list_title"])]
    y = 150
    for (nm,dom,pr,dl,dc,col,let) in L["items"]:
        g += [R(24,y,772,196,30,CARD), R(48,y+50,92,92,20,col), TX(94,y+112,let,48,"#fff",700,"middle"),
              TX(164,y+56,nm,30,INK,700), TX(164,y+92,dom,22,SUB), TX(164,y+142,pr,36,V,700)]
        if dl: g.append(TX(164+ (len(pr)*21)+24,y+140,dl,24,dc,600))
        g.append(TX(164,y+176,L["status"],20,SUB))
        g += [R(700,y+44,64,64,12,"none"),]
        y += 216
    return "".join(g)

def field(x,y,w,label,val,h=84):
    return R(x,y,w,h,12,"none","#8C88A6",2)+TX(x+22,y-0+ (h/2+10),val,28,INK)+R(x+14,y-14,len(label)*15+14,26,0,"#FFFBFF")+TX(x+22,y+6,label,20,SUB)

def screen_add(L):
    g = [R(0,0,820,1800,0,"#FFFBFF"), appbar(L["add_title"])]
    g.append(field(30,170,760,L["url_lbl"],L["url"]))
    g += [R(30,290,230,76,38,V), TX(145,338,L["find"],26,"#fff",600,"middle"),
          R(280,290,280,76,38,"none","#8C88A6",2), TX(420,338,L["mark"],26,V,600,"middle")]
    g.append(TX(30,420,L["found"],26,T,600))
    g += [R(30,445,760,150,26,CARD), R(56,480,80,80,18,"#E8590C"), TX(96,538,"K",42,"#fff",700,"middle"),
          TX(164,500,L["det"],22,SUB), TX(164,552,L["items"][0][2],46,V,700)]
    g.append(field(30,650,760,L["name_lbl"],L["name"]))
    g.append(TX(30,790,L["freq"],28,INK,700))
    x = 30
    for i,c in enumerate(L["chips"]):
        w = len(c)*15+50
        g += [R(x,815,w,64,16,("#E6DEFF" if i==1 else "none"),(None if i==1 else "#8C88A6"),2), TX(x+w/2,857,c,22,INK,500,"middle")]
        x += w+12
    g.append(field(30,930,760,L["hours"],L["hours_v"]))
    g.append(TX(30,1070,L["rng"],28,INK,700))
    g += [field(30,1100,368,L["mn"],L["mn_v"]), field(422,1100,368,L["mx"],L["mx_v"])]
    g += [TX(30,1260,L["drop"],26,INK), R(690,1226,100,52,26,V), f'<circle cx="760" cy="1252" r="20" fill="#fff"/>']
    g += [R(30,1340,760,90,45,V), TX(410,1398,L["start"],30,"#fff",700,"middle")]
    return "".join(g)

def screen_detail(L):
    g = [R(0,0,820,1800,0,"#FFFBFF"), appbar(L["det_title"])]
    g += [R(24,150,772,230,30,CARD), R(50,200,100,100,22,"#E8590C"), TX(100,270,"K",54,"#fff",700,"middle"),
          TX(180,218,L["items"][0][0],32,INK,700), TX(180,256,L["items"][0][1],22,SUB), TX(180,332,L["items"][0][2],54,V,700)]
    g += [R(24,410,300,76,38,V), TX(174,458,L["check"],26,"#fff",600,"middle"),
          R(344,410,230,76,38,"none","#8C88A6",2), TX(459,458,L["open"],26,V,600,"middle")]
    pos = [(24,520),(420,520),(24,690),(420,690)]
    for (lab,val,sub),(x,y) in zip(L["st"],pos):
        g += [R(x,y,376,150,26,CARD), TX(x+24,y+42,lab,22,SUB,500), TX(x+24,y+92,val,36,INK,700), TX(x+24,y+130,sub,20,SUB)]
    g += [R(24,870,772,420,30,"#fff","#D9D4E8",2), TX(50,920,L["chart"],26,INK,700)]
    # step chart
    pts = [(0,0.55),(0.12,0.40),(0.28,0.62),(0.40,0.30),(0.55,0.50),(0.70,0.78),(0.85,1.0),(1.0,1.0)]
    cx,cy,cw,ch = 70,960,680,260
    path = f"M{cx+pts[0][0]*cw},{cy+pts[0][1]*ch}"
    prev = pts[0][1]
    for (px,py) in pts[1:]:
        path += f" L{cx+px*cw},{cy+prev*ch} L{cx+px*cw},{cy+py*ch}"; prev = py
    g += [f'<line x1="{cx}" y1="{cy}" x2="{cx+cw}" y2="{cy}" stroke="#D9D4E8" stroke-width="2"/>',
          f'<line x1="{cx}" y1="{cy+ch}" x2="{cx+cw}" y2="{cy+ch}" stroke="#D9D4E8" stroke-width="2"/>',
          f'<path d="{path}" fill="none" stroke="{V}" stroke-width="6" stroke-linecap="round" stroke-linejoin="round"/>']
    for (px,py) in pts[:-1]:
        g.append(f'<circle cx="{cx+px*cw}" cy="{cy+py*ch}" r="9" fill="{V}"/>')
    return "".join(g)

def screen_notif(L):
    g = ['<defs><linearGradient id="nb" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#2A1F7A"/><stop offset="1" stop-color="#0B6E64"/></linearGradient></defs>',
         R(0,0,820,1800,0,"url(#nb)"), TX(410,260,"09:41",150,"#fff",300,"middle"), TX(410,330,"Pazartesi, 16 Kasım" if L is LANG["tr"] else "Monday, November 16",34,"#E6E1FF",400,"middle")]
    def notif(y,t,b):
        lines = b.split("\n")
        s = [R(30,y,760,260,36,"#FFFFFFEE")]
        s.append(R(60,y+30,56,56,14,V)); s.append(tag_logo(66,y+47,0.9))
        s.append(TX(134,y+66,L["notif_app"],24,SUB,500))
        s.append(TX(60,y+130,t,34,INK,700))
        s.append(TX(60,y+176,lines[0],28,INK,500))
        s.append(TX(60,y+216,lines[1],26,SUB))
        return "".join(s)
    g.append(notif(430,L["n1t"],L["n1"])); g.append(notif(720,L["n2t"],L["n2"]))
    return "".join(g)

def phone(inner, x, y, w=860, h=1700, scale=None):
    sw = w-40
    sc = sw/820
    return (f'<defs><clipPath id="sc{x}"><rect x="{x+20}" y="{y+20}" width="{sw}" height="{h}" rx="{70*sw/840:.0f}"/></clipPath></defs>'
            f'<rect x="{x}" y="{y}" width="{w}" height="{h+40}" rx="{90*w/860:.0f}" fill="#0F0E17"/>'
            f'<g clip-path="url(#sc{x})"><g transform="translate({x+20},{y+20}) scale({sc})">{inner}</g></g>')

def screenshot(L, idx, inner, path):
    c1,c2 = L["caps"][idx]
    svg = (f'<svg xmlns="http://www.w3.org/2000/svg" width="1080" height="1920" viewBox="0 0 1080 1920">'
           f'<defs><linearGradient id="bg" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="{V}"/><stop offset="1" stop-color="{T}"/></linearGradient></defs>'
           f'<rect width="1080" height="1920" fill="url(#bg)"/>'
           + TX(540,175,c1,78,"#fff",800,"middle") + TX(540,270,c2,78,"#fff",800,"middle")
           + phone(inner, 110, 370, 860, 1560) + '</svg>')
    open(path+".svg","w",encoding="utf-8").write(svg)
    subprocess.run(["rsvg-convert","-w","1080","-h","1920",path+".svg","-o",path+".png"],check=True)

def feature(L, path):
    inner = screen_list(L)
    svg = (f'<svg xmlns="http://www.w3.org/2000/svg" width="1024" height="500" viewBox="0 0 1024 500">'
           f'<defs><linearGradient id="bg" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="{V}"/><stop offset="1" stop-color="{T}"/></linearGradient></defs>'
           f'<rect width="1024" height="500" fill="url(#bg)"/>'
           + tag_logo(64,72,3.2) +
           TX(60,282,"PricePulse",92,"#fff",800) +
           TX(64,340,L["feat"][0],38,"#fff",600) + TX(64,386,L["feat"][1],38,"#E6FFFA",600)
           + phone(inner, 660, 60, 300, 700) + '</svg>')
    open(path+".svg","w",encoding="utf-8").write(svg)
    subprocess.run(["rsvg-convert","-w","1024","-h","500",path+".svg","-o",path+".png"],check=True)

for code,L in LANG.items():
    d = f"{OUT}/{code}"; os.makedirs(d, exist_ok=True)
    feature(L, f"{d}/feature_graphic_1024x500")
    for i,(fn,inner) in enumerate([("list",screen_list(L)),("add",screen_add(L)),("detail",screen_detail(L)),("notification",screen_notif(L))]):
        screenshot(L, i, inner, f"{d}/screenshot_{i+1}_{fn}")
print("done")
