"""EpubForge mock-ups in the Odin design language. Renders design/mock-*.png with Playwright.
Colours: two sample wallpaper (Material You) palettes; the app takes the real ones from the phone."""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).parent))
from icons import ICONS
HERE = pathlib.Path(__file__).parent
FONT = (HERE.parent / "app/src/main/res/font/outfit_variable.ttf").resolve().as_uri()

DARK = dict(dark=True, tonal="#262C36", bg="#0D1016", s1="#171B23", bar="#21262F", ink="#E3E5EC", mut="#9298A8", pri="#AAC7FF", onpri="#0A2C5C",
            sel="#AAC7FF", onsel="#0A2C5C", out="rgba(150,170,200,.16)", track="#2A303B", acc="#F4B43A", good="#5BD69B", err="#FF8A7A")
LIGHT = dict(dark=False, tonal="#E4EAE1", bg="#EEF3EB", s1="#FFFFFF", bar="#FFFFFF", ink="#18201A", mut="#5B665A", pri="#3B6A3A", onpri="#FFFFFF",
             sel="#2C322B", onsel="#FFFFFF", out="rgba(24,32,26,.06)", track="#E1E8DE", acc="#8A5A00", good="#187346", err="#B3261E")

def ic(name, size=24, color="currentColor"):
    g = ""
    for d, s, e, k in ICONS[name]:
        op = ' opacity=".42"' if s else ""
        if k: g += f'<path d="{d}" fill="none" stroke="currentColor" stroke-width="{k}" stroke-linecap="round" stroke-linejoin="round"{op}/>'
        else: g += f'<path d="{d}" fill="currentColor"{op}{" fill-rule=\"evenodd\"" if e else ""}/>'
    return f'<svg width="{size}" height="{size}" viewBox="0 0 24 24" style="color:{color};flex:none">{g}</svg>'

def line(path, size=24, w=2.2, color="currentColor"):
    return f'<svg width="{size}" height="{size}" viewBox="0 0 24 24" fill="none" stroke="{color}" stroke-width="{w}" stroke-linecap="round" stroke-linejoin="round" style="flex:none">{path}</svg>'
BACK = '<path d="M19 12H5M11 6l-6 6 6 6"/>'; DOTS = '<circle cx="12" cy="5" r="1.4" fill="currentColor"/><circle cx="12" cy="12" r="1.4" fill="currentColor"/><circle cx="12" cy="19" r="1.4" fill="currentColor"/>'
CHEV = '<path d="M9 6l6 6-6 6"/>'; SEARCH = '<circle cx="11" cy="11" r="6.5"/><path d="M16 16l4.5 4.5"/>'; CHECK = '<path d="M5 12.5l4.5 4.5L19 7.5"/>'

def edge(T): return ("box-shadow:0 0 0 1px %s, inset 0 1px 0 rgba(255,255,255,.07), 0 10px 24px rgba(0,0,0,.5)" % T["out"]) if T["dark"] \
    else "box-shadow:0 0 0 1px rgba(24,32,26,.06), 0 2px 4px rgba(24,32,26,.06), 0 10px 26px rgba(24,32,26,.10)"
def card(T, inner, extra=""): return f'<div style="background:{T["s1"]};border-radius:24px;{edge(T)};{extra}">{inner}</div>'
def pillshadow(T): return "box-shadow:0 12px 30px rgba(0,0,0,%s)" % (".45" if T["dark"] else ".16")
def roundbtn(T, inner): return f'<div style="width:52px;height:52px;border-radius:99px;background:{T["bg"]};display:grid;place-items:center;color:{T["ink"]}">{inner}</div>'
def brand(T): return f'<div style="width:52px;height:52px;border-radius:99px;background:{T["pri"]}29;display:grid;place-items:center">{ic("Book",28,T["pri"])}</div>'

def topbar(T, title, sub=None, left=None, right=None):
    left = left or brand(T)
    right = right if right is not None else roundbtn(T, line(SEARCH))
    s = f'<div style="font-size:12px;color:{T["mut"]};margin-top:1px">{sub}</div>' if sub else ""
    return f'''<div style="padding:14px 16px 6px"><div style="height:68px;box-sizing:border-box;padding:8px;border-radius:99px;background:{T["bar"]};{pillshadow(T)};display:flex;align-items:center;gap:8px">
      {left}<div style="flex:1;text-align:center;min-width:0"><div style="font-size:18px;font-weight:600;color:{T["ink"]};white-space:nowrap;overflow:hidden;text-overflow:ellipsis">{title}</div>{s}</div>{right}</div></div>'''

TABS = [("Library", "Library"), ("Updates", "Updates"), ("History", "History"), ("Downloads", "Downloads"), ("More", "More")]
def navbar(T, sel, badge=None):
    items = ""
    for icon, name in TABS:
        on = name == sel
        b = f'<span style="position:absolute;top:6px;right:4px;min-width:18px;height:18px;padding:0 4px;box-sizing:border-box;border-radius:99px;background:{T["err"]};color:{"#3a0a05" if T["dark"] else "#fff"};font-size:11px;font-weight:700;display:grid;place-items:center">{badge}</span>' if (badge and name == "Downloads") else ""
        if on: items += f'<div style="height:52px;padding:0 12px;border-radius:99px;background:{T["sel"]};color:{T["onsel"]};display:flex;align-items:center;gap:6px;position:relative"><span style="position:relative;display:grid">{ic(icon,28)}{b.replace('top:6px;right:4px','top:-6px;right:-10px')}</span><span style="font-size:14px;font-weight:600">{name}</span></div>'
        else: items += f'<div style="height:52px;width:48px;display:grid;place-items:center;color:{T["mut"]};position:relative">{ic(icon,28)}{b}</div>'
    return f'''<div style="position:absolute;left:12px;right:12px;bottom:18px;height:68px;box-sizing:border-box;padding:8px;border-radius:99px;background:{T["bar"]};{pillshadow(T)};display:flex;align-items:center;justify-content:space-between">{items}</div>'''

def chip(T, t, on=False):
    st = f"background:{T['sel']};color:{T['onsel']}" if on else f"background:{T['bar'] if T['dark'] else '#E4EAE1'};color:{T['ink']};box-shadow:inset 0 0 0 1px {T['mut']}"
    return f'<span style="height:38px;padding:0 14px;border-radius:99px;display:inline-flex;align-items:center;font-size:14px;font-weight:600;white-space:nowrap;{st}">{t}</span>'
def overline(T, t): return f'<div style="font-size:11px;font-weight:600;letter-spacing:1px;text-transform:uppercase;color:{T["mut"]};margin:8px 4px 0">{t}</div>'

COVERS = [("Ashes of the Ninth Sky", "#5B3FA8", "#E0864A", 4), ("Clockwork Tides", "#14606B", "#7FD1C4", 0), ("The Quiet Arcanist", "#2B3A67", "#C8A2FF", 12),
          ("Salt & Starlight", "#8A2D3B", "#F2C14E", 0), ("Ledger of Small Gods", "#3E5A2A", "#B9E28C", 2), ("Ironvale Academy", "#4A2E1F", "#E7A66B", 0),
          ("Hollow Crown Online", "#1F3B57", "#6FB7FF", 7), ("A Map of Quiet Things", "#5C2450", "#FF9BCB", 0), ("Wyrmsong", "#22303C", "#9FD6E8", 1)]
def cover(t, a, b, w=None, h=None, r=16, fs=13):
    words = t.split()
    return f'''<div style="width:{w or '100%'};{'height:'+str(h)+'px' if h else 'aspect-ratio:2/3'};border-radius:{r}px;background:linear-gradient(155deg,{a} 0%,{a} 45%,{b} 140%);position:relative;overflow:hidden;box-shadow:0 0 0 1px rgba(255,255,255,.06)">
      <div style="position:absolute;inset:auto -20% -30% auto;width:90%;aspect-ratio:1;border-radius:99px;background:{b};opacity:.35"></div>
      <div style="position:absolute;left:10px;right:10px;bottom:12px;color:#fff;font-size:{fs}px;font-weight:700;line-height:1.15;text-shadow:0 1px 2px rgba(0,0,0,.4)">{t}</div></div>'''

def fab(T, label, icon="Add"):
    return f'<div style="position:absolute;right:20px;bottom:104px;height:56px;padding:0 20px 0 16px;border-radius:20px;background:{T["pri"] if T["dark"] else "#BCF0B4"};color:{T["onpri"] if T["dark"] else "#002204"};display:flex;align-items:center;gap:10px;font-size:15px;font-weight:600;{pillshadow(T)}">{ic(icon,24)}{label}</div>'

def library(T):
    b = topbar(T, "Library", "9 stories · 26 new chapters", right=roundbtn(T, line(SEARCH)))
    b += f'<div style="display:flex;gap:8px;padding:8px 16px 4px">{chip(T,"All",True)}{chip(T,"Reading")}{chip(T,"Unread")}{chip(T,"Books")}</div>'
    tiles = ""
    for t, a, c, n in COVERS:
        bd = f'<span style="position:absolute;top:8px;right:8px;height:22px;padding:0 8px;border-radius:99px;background:{T["sel"]};color:{T["onsel"]};font-size:12px;font-weight:700;display:grid;place-items:center">{n}</span>' if n else ""
        tiles += f'<div><div style="position:relative">{cover(t,a,c)}{bd}</div><div style="margin-top:6px;font-size:13px;font-weight:500;color:{T["ink"]};line-height:1.25;display:-webkit-box;-webkit-line-clamp:2;-webkit-box-orient:vertical;overflow:hidden">{t}</div></div>'
    b += f'<div style="display:grid;grid-template-columns:repeat(3,1fr);gap:14px 12px;padding:10px 16px">{tiles}</div>'
    return b + fab(T, "Add story") + navbar(T, "Library", 3)

def story(T):
    t, a, c, _ = COVERS[0]
    b = topbar(T, t, "Royal Road", left=roundbtn(T, line(BACK)), right=roundbtn(T, line(DOTS)))
    hero = f'''<div style="display:flex;gap:14px;padding:16px">{cover(t,a,c,w='96px',h=144,r=14,fs=11)}<div style="flex:1;min-width:0">
      <div style="font-size:20px;font-weight:600;color:{T["ink"]};line-height:1.2">{t}</div><div style="font-size:14px;color:{T["mut"]};margin-top:4px">by Maren Holt</div>
      <div style="display:flex;gap:6px;margin-top:10px;flex-wrap:wrap"><span style="height:26px;padding:0 10px;border-radius:99px;background:{T["good"]}26;color:{T["good"]};font-size:12px;font-weight:600;display:inline-flex;align-items:center">Ongoing</span><span style="height:26px;padding:0 10px;border-radius:99px;background:{T["pri"]}26;color:{T["pri"]};font-size:12px;font-weight:600;display:inline-flex;align-items:center">212 chapters</span></div>
      <div style="margin-top:12px;height:6px;border-radius:99px;background:{T["track"]}"><div style="width:61%;height:100%;border-radius:99px;background:{T["pri"]}"></div></div>
      <div style="font-size:12px;color:{T["mut"]};margin-top:6px">Chapter 129 of 212 · 61%</div></div></div>'''
    btn = lambda lbl, icon, prim=False, flex="flex:1": f'<div style="{flex};height:52px;border-radius:99px;display:flex;align-items:center;justify-content:center;gap:8px;font-size:15px;font-weight:600;{"background:"+T["pri"]+";color:"+T["onpri"] if prim else "background:"+T["tonal"]+";color:"+T["ink"]}">{ic(icon,22)}{lbl}</div>'
    group = f'<div style="display:flex;gap:6px;padding:0 16px 16px">{btn("Resume ch. 129","Read",True,"flex:1.6")}{btn("","Downloads",flex="width:64px")}{btn("","Export",flex="width:64px")}</div>'
    b += f'<div style="padding:6px 16px 0">{card(T, hero+group)}</div>'
    b += f'<div style="display:flex;align-items:center;padding:14px 20px 6px"><div style="flex:1;font-size:18px;font-weight:600;color:{T["ink"]}">Chapters</div><span style="font-size:13px;color:{T["mut"]}">Newest first</span></div>'
    rows = ""
    chs = [(212,"The Ninth Sky Burns","2 h ago",0,0),(211,"Interlude — Ash Market","Yesterday",0,0),(210,"What the Ledger Owed","3 days ago",1,0),(130,"A Door in the Rain","Nov 2",1,0),(129,"Embers, Counted","Nov 1",1,1),(128,"The Long Stair","Oct 30",1,2)]
    for i,(n,tt,d,dl,rd) in enumerate(chs):
        col = T["mut"] if rd==2 else T["ink"]
        state = (line(CHECK,20,2.4,T["good"]) if dl else f'<div style="width:40px;height:40px;border-radius:99px;display:grid;place-items:center;background:{T["pri"]}24">{ic("Downloads",20,T["pri"])}</div>')
        bar = f'<div style="margin-top:6px;height:4px;width:70%;border-radius:99px;background:{T["track"]}"><div style="width:35%;height:100%;border-radius:99px;background:{T["pri"]}"></div></div>' if rd==1 else ""
        dot = f'<span style="width:8px;height:8px;border-radius:99px;background:{T["pri"]};display:inline-block;margin-right:8px"></span>' if (rd==0 and i<2) else ""
        rows += (f'<div style="height:1px;background:{T["out"] if T["dark"] else "#E6ECE3"};margin:0 16px"></div>' if i else "") + f'''<div style="display:flex;align-items:center;gap:12px;padding:12px 16px;min-height:44px">
           <div style="flex:1;min-width:0"><div style="font-size:15px;font-weight:{600 if rd==0 else 500};color:{col};white-space:nowrap;overflow:hidden;text-overflow:ellipsis">{dot}{n}. {tt}</div>
           <div style="font-size:12px;color:{T["mut"]};margin-top:2px">{d}{" · read" if rd==2 else ""}</div>{bar}</div>{state}</div>'''
    b += f'<div style="padding:0 16px">{card(T, rows)}</div>'
    return b

def downloads(T):
    b = topbar(T, "Downloads", "3 stories · 38 chapters left", right=roundbtn(T, line(DOTS)))
    ring = f'''<svg width="64" height="64" viewBox="0 0 64 64"><path d="M32 6c4 0 5 3 8 4s6-1 9 2 0 6 1 9 4 4 4 8-3 5-4 8 1 6-2 9-6 0-9 1-4 4-8 4-5-3-8-4-6 1-9-2 0-6-1-9-4-4-4-8 3-5 4-8-1-6 2-9 6 0 9-1 4-4 8-4z" fill="{T["pri"]}"/></svg>'''
    hero = f'''<div style="display:flex;align-items:center;gap:16px;padding:16px">{ring}<div style="flex:1"><div style="font-size:11px;font-weight:600;letter-spacing:1px;color:{T["mut"]}">DOWNLOADING</div>
        <div style="font-size:28px;font-weight:600;color:{T["ink"]};font-variant-numeric:tabular-nums;line-height:1.1;margin-top:4px">38<span style="font-size:13px;font-weight:500;color:{T["mut"]};margin-left:6px">chapters left</span></div>
        <div style="font-size:13px;color:{T["mut"]};margin-top:4px">Pacing 1.5 s between requests · Royal Road</div></div></div>
        <div style="display:flex;gap:8px;padding:0 16px 16px"><div style="flex:1;height:44px;border-radius:99px;background:{T["tonal"]};color:{T["ink"]};display:grid;place-items:center;font-size:14px;font-weight:600">Pause</div><div style="flex:1;height:44px;border-radius:99px;box-shadow:inset 0 0 0 1px {T["mut"]};color:{T["err"]};display:grid;place-items:center;font-size:14px;font-weight:600">Cancel all</div></div>'''
    b += f'<div style="padding:6px 16px 0">{card(T, hero)}</div>'
    warn = f'''<div style="display:flex;gap:12px;align-items:center;padding:14px 16px"><div style="width:46px;height:46px;border-radius:99px;background:{T["acc"]}24;display:grid;place-items:center">{ic("Globe",24,T["acc"])}</div>
       <div style="flex:1"><div style="font-size:15px;font-weight:600;color:{T["ink"]}">Verification needed</div><div style="font-size:13px;color:{T["mut"]}">royalroad.com wants to check you're human.</div></div>
       <div style="height:40px;padding:0 16px;border-radius:99px;background:{T["acc"]};color:#2B1A00;display:grid;place-items:center;font-size:14px;font-weight:600">Open</div></div>'''
    b += f'<div style="padding:12px 16px 0">{card(T, warn)}</div>' + f'<div style="padding:4px 16px">{overline(T,"Queue")}</div>'
    rows = ""
    for i,(t,a,c,_),(done,tot,st) in zip(range(3), COVERS[:3], [(17,32,"Chapter 146 · 2.1 MB"),(0,6,"Waiting"),(0,0,"Waiting")]):
        tot = tot or 12
        pr = f'<div style="margin-top:8px;height:6px;border-radius:99px;background:{T["track"]}"><div style="width:{int(100*done/tot)}%;height:100%;border-radius:99px;background:{T["pri"]}"></div></div>'
        rows += (f'<div style="height:1px;background:{T["out"] if T["dark"] else "#E6ECE3"};margin:0 16px"></div>' if i else "") + f'''<div style="display:flex;gap:12px;align-items:center;padding:12px 16px">{cover(t,a,c,w='40px',h=60,r=8,fs=0)}
          <div style="flex:1;min-width:0"><div style="font-size:15px;font-weight:600;color:{T["ink"]}">{t}</div><div style="font-size:12px;color:{T["mut"]};margin-top:2px">{done} of {tot} · {st}</div>{pr}</div></div>'''
    b += f'<div style="padding:0 16px">{card(T, rows)}</div>'
    return b + navbar(T, "Downloads", 38)

def more(T):
    b = topbar(T, "More", right=roundbtn(T, ic("About",24)))
    hero = f'''<div style="display:flex;flex-direction:column;align-items:center;padding:22px 16px 18px">
       <div style="width:76px;height:76px;border-radius:99px;background:{T["pri"]}29;display:grid;place-items:center">{ic("Book",42,T["pri"])}</div>
       <div style="font-size:24px;font-weight:600;color:{T["ink"]};margin-top:10px">EpubForge</div><div style="font-size:13px;color:{T["mut"]}">Version 1.5.0 · up to date</div></div>'''
    b += f'<div style="padding:6px 16px 0">{card(T, hero)}</div>'
    def row(icon, t, s, i, tone=None):
        c = tone or T["pri"]
        return (f'<div style="height:1px;background:{T["out"] if T["dark"] else "#E6ECE3"};margin:0 16px"></div>' if i else "") + f'''<div style="display:flex;align-items:center;gap:14px;padding:10px 16px;min-height:46px">
           <div style="width:46px;height:46px;border-radius:99px;background:{c}24;display:grid;place-items:center">{ic(icon,24,c)}</div>
           <div style="flex:1;min-width:0"><div style="font-size:16px;font-weight:600;color:{T["ink"]}">{t}</div><div style="font-size:13px;color:{T["mut"]}">{s}</div></div>{line(CHEV,22,2.2,T["mut"])}</div>'''
    b += f'<div style="padding:4px 16px">{overline(T,"Library")}</div>'
    b += f'<div style="padding:0 16px">{card(T, row("Sync","Backup and sync","WebDAV · synced today",0)+row("Import","Import a file","EPUB, PDF, FB2, MOBI, CBZ",1))}</div>'
    b += f'<div style="padding:4px 16px">{overline(T,"App")}</div>'
    b += f'<div style="padding:0 16px">{card(T, row("Settings","Settings","Appearance, request pacing, retries",0)+row("Options","WebToEpub options","Author notes, images, chapter limits",1)+row("About","About","Updates, versions and licences",2))}</div>'
    return b + navbar(T, "More")

def screen(T, body, name):
    return f'''<div class="phone" style="background:{T["bg"]}"><div style="height:24px;display:flex;justify-content:space-between;align-items:center;padding:6px 24px 0;font-size:13px;font-weight:600;color:{T["ink"]}"><span>23:05</span><span style="width:12px;height:12px;border-radius:99px;background:#000;box-shadow:0 0 0 2px {T["track"]}"></span><span>82%</span></div>{body}</div>'''

def page(screens, title):
    return f'''<!doctype html><html><head><meta charset="utf-8"><style>@font-face{{font-family:Outfit;src:url("{FONT}")}}
      body{{margin:0;padding:28px;background:#5f6470;font-family:Outfit,system-ui,sans-serif;font-feature-settings:"tnum"}}
      h1{{color:#fff;font-size:20px;font-weight:600;margin:0 0 16px}} .row{{display:flex;gap:28px;align-items:flex-start}}
      .phone{{width:360px;height:780px;border-radius:28px;overflow:hidden;position:relative;flex:none;box-shadow:0 20px 50px rgba(0,0,0,.35)}}
      .cap{{color:#e8eaf0;font-size:14px;margin-top:10px;text-align:center}}</style></head><body><h1>{title}</h1><div class="row">{screens}</div></body></html>'''

def col(T, fn, cap): return f'<div>{screen(T, fn(T), cap)}<div class="cap">{cap}</div></div>'

if __name__ == "__main__":
    from playwright.sync_api import sync_playwright
    sets = {
        "mock-dark": ("EpubForge · Odin design · dark (sample blue wallpaper)", [(DARK, library, "Library"), (DARK, story, "Story"), (DARK, downloads, "Downloads"), (DARK, more, "More")]),
        "mock-light": ("EpubForge · Odin design · light (sample green wallpaper)", [(LIGHT, library, "Library"), (LIGHT, story, "Story"), (LIGHT, downloads, "Downloads"), (LIGHT, more, "More")]),
    }
    with sync_playwright() as p:
        br = p.chromium.launch()
        for name, (title, items) in sets.items():
            html = page("".join(col(T, f, c) for T, f, c in items), title)
            (HERE / f"{name}.html").write_text(html)
            pg = br.new_page(viewport={"width": 1600, "height": 900}, device_scale_factor=1.5)
            pg.goto((HERE / f"{name}.html").as_uri()); pg.wait_for_timeout(300)
            pg.screenshot(path=str(HERE / f"{name}.png"), full_page=True)
        br.close()
