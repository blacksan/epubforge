import os, math
from playwright.sync_api import sync_playwright

D = os.path.dirname(os.path.abspath(__file__))
FONT = 'file://' + os.path.join(D, '../../app/src/main/res/font/outfit_variable.ttf')
SPARK = "M0-62c8 30 22 46 52 56-30 10-44 26-52 56-8-30-22-46-52-56 30-10 44-26 52-56z"

COL = dict(bg='#3F51B5', gap='#3F51B5', ink='#151A2E', groove='#2E3766', cream='#FFF4DC',
           pline='#E3CFA4', ember='#FF6B35', amber='#F4B43A', spark='#F4B43A', cover='#151A2E')
THEME = dict(bg='#2E3561', gap='#2E3561', ink='#D7DDFF', groove='#2E3561', cream='#D7DDFF',
             pline='#2E3561', ember='#D7DDFF', amber='#D7DDFF', spark='#2E3561', cover='#D7DDFF')

def rr(x, y, w, h, tl, tr, br, bl):
    return (f"M{x+tl},{y}H{x+w-tr}Q{x+w},{y} {x+w},{y+tr}V{y+h-br}Q{x+w},{y+h} {x+w-br},{y+h}"
            f"H{x+bl}Q{x},{y+h} {x},{y+h-bl}V{y+tl}Q{x},{y} {x+tl},{y}z")

def spark(cx, cy, s, fill, gap=None, gw=0):
    st = f' stroke="{gap}" stroke-width="{gw}" stroke-linejoin="round" paint-order="stroke"' if gap else ''
    return f'<path transform="translate({cx} {cy}) scale({s})" d="{SPARK}" fill="{fill}"{st}/>'

def page(c, ang, fill, X=140, Y=112, W=176, H=252, piv=(150, 364), gap=0, line=None, lw=0, r=12):
    st = ''
    if gap: st += f' stroke="{gap}" stroke-width="{gap_w(gap, line, lw)}"'
    return (f'<path transform="rotate({ang} {piv[0]} {piv[1]})" d="{rr(X,Y,W,H,10,r,r,10)}" fill="{fill}" '
            f'stroke="{line or c["gap"]}" stroke-width="{lw or 7}" stroke-linejoin="round" paint-order="stroke"/>')

def gap_w(*a): return 0

def cover(c, ang, fill=None, X=140, Y=112, W=176, H=252, piv=(150, 364), spine=True, band=False,
          sp=None, extra=''):
    fill = fill or c['cover']
    out = f'<g transform="rotate({ang} {piv[0]} {piv[1]})">'
    out += f'<path d="{rr(X,Y,W,H,22,12,12,22)}" fill="{fill}" stroke="{c["gap"]}" stroke-width="8" stroke-linejoin="round" paint-order="stroke"/>'
    if band:
        out += f'<path d="{rr(X,Y,34,H,22,0,0,22)}" fill="{c["groove"]}"/>'
    if spine:
        out += f'<path d="M{X+36} {Y+14}V{Y+H-14}" stroke="{c["groove"]}" stroke-width="5" stroke-linecap="round"/>'
    if sp:
        out += spark(sp[0], sp[1], sp[2], c['spark'])
    out += extra + '</g>'
    return out

def pg(c, ang, fill, line=None, lw=7, **k):
    return page(c, ang, fill, line=line, lw=lw, **k)

# ---------- variants: each returns artwork markup for palette c ----------
def e5_1(c):  # faithful clean-up
    return (pg(c, 24, c['ember'], X=146, Y=100, piv=(156, 352)) +
            pg(c, 12, c['cream'], X=146, Y=100, piv=(156, 352)) +
            cover(c, -4, X=146, Y=100, piv=(156, 352), spine=False, sp=(234, 226, .85)))

def e5_2(c):  # spine and binding
    return (pg(c, 20, c['ember'], X=130, Y=104, W=196, H=256, piv=(140, 360)) +
            pg(c, 9, c['cream'], X=130, Y=104, W=196, H=256, piv=(140, 360), line=c['pline'], lw=4) +
            cover(c, -4, X=130, Y=104, W=196, H=256, piv=(140, 360), band=True, sp=(246, 232, .8)))

def e5_3(c):  # page block thickness, wider opening
    pages = pg(c, 26, c['ember'], X=146, Y=100, W=172, piv=(156, 352))
    for a in (19, 15, 11, 7):
        pages += pg(c, a, c['cream'], X=146, Y=100, W=172, piv=(156, 352), line=c['pline'], lw=3)
    return pages + cover(c, -10, X=146, Y=100, W=172, piv=(156, 352), band=True, sp=(238, 226, .8))

def e5_4(c):  # spark rising out of the gap
    return (pg(c, 22, c['ember'], X=130, Y=130, W=176, H=240, piv=(140, 370)) +
            pg(c, 10, c['cream'], X=130, Y=130, W=176, H=240, piv=(140, 370)) +
            cover(c, -6, X=130, Y=130, W=176, H=240, piv=(140, 370), band=True) +
            spark(320, 152, .85, c['amber'], c['gap'], 6))

def e5_5(c):  # ember glow edge + ribbon
    ribbon = f'<path d="M262 352H298V412L280 396L262 412z" fill="{c["amber"]}" stroke="{c["gap"]}" stroke-width="6" stroke-linejoin="round" paint-order="stroke" transform="rotate(8 156 352)"/>'
    return (pg(c, 22, c['cream'], X=146, Y=100, piv=(156, 352), line=c['pline'], lw=3) +
            pg(c, 14, c['cream'], X=146, Y=100, piv=(156, 352), line=c['pline'], lw=3) +
            ribbon +
            pg(c, 5.5, c['ember'], X=146, Y=100, piv=(156, 352)) +
            cover(c, -5, X=146, Y=100, piv=(156, 352), band=True, sp=(238, 226, .8)))

def e5_6(c):  # small embers drifting up
    dots = (f'<circle cx="356" cy="122" r="9" fill="{c["amber"]}"/>'
            f'<circle cx="388" cy="158" r="6.5" fill="{c["ember"]}"/>'
            f'<circle cx="332" cy="104" r="5" fill="{c["ember"]}"/>')
    return (pg(c, 20, c['ember'], X=130, Y=130, W=176, H=244, piv=(140, 374)) +
            pg(c, 9, c['cream'], X=130, Y=130, W=176, H=244, piv=(140, 374)) +
            cover(c, -5, X=130, Y=130, W=176, H=244, piv=(140, 374), band=True, sp=(238, 252, .62)) + dots)

def e5_7(c):  # inverted
    return (pg(c, 22, c['ember'], X=140, Y=104, piv=(150, 356)) +
            pg(c, 11, c['cream'], X=140, Y=104, piv=(150, 356), line=c['pline'], lw=3) +
            cover(c, -5, X=140, Y=104, piv=(150, 356), band=True, sp=(228, 230, .85)))

def e5_8(c):  # gradient, wide fan
    return (pg(c, 34, c['ember'], X=170, Y=104, W=168, H=248, piv=(176, 352)) +
            pg(c, 22, c['cream'], X=170, Y=104, W=168, H=248, piv=(176, 352), line=c['pline'], lw=3) +
            pg(c, 12, c['cream'], X=170, Y=104, W=168, H=248, piv=(176, 352), line=c['pline'], lw=3) +
            cover(c, -14, X=170, Y=104, W=168, H=248, piv=(176, 352), band=True, sp=(262, 228, .78)))

SHIFT = {'e5_3': (0, -14), 'e5_8': (-16, -14), 'e5_2': (0, -6)}
INV = dict(COL, bg='#151A2E', gap='#151A2E', cover='#3F51B5', groove='#2F3E96', ink='#3F51B5')
GRAD = dict(COL, gap='#3A4AAA')
THEME_INV = THEME

V = [
 ('E5.1 · Indigo Fan', 'A faithful clean-up: ink cover with its spark, cream page and ember page fanning out behind.', e5_1, COL, None),
 ('E5.2 · Bound', 'Adds a rounded binding band and groove on the cover, with a wider cover and only a sliver of pages.', e5_2, COL, None),
 ('E5.3 · Page Block', 'A thick block of fine-edged cream pages and a wider opening angle make it feel like real paper.', e5_3, COL, None),
 ('E5.4 · Rising Spark', 'The spark is lifted out of the gap between cover and pages instead of sitting on the cover.', e5_4, COL, None),
 ('E5.5 · Glow Edge', 'A narrow ember page glows along the cover edge, with an amber bookmark hanging from the bottom.', e5_5, COL, None),
 ('E5.6 · Embers', 'A small spark on the cover while loose embers drift up and away from the opening book.', e5_6, COL, None),
 ('E5.7 · Night Forge', 'Inverted: ink background with an indigo cover, keeping the amber spark and ember page.', e5_7, INV, None),
 ('E5.8 · Deep Fan', 'A subtle indigo-to-deep-indigo background and a wide, generous fan of pages.', e5_8, GRAD, ('#4C5FCB', '#2B3790')),
]

def svg(fn, pal, grad, size, mode='icon', themed=False):
    c = THEME if themed else pal
    defs = ''
    bgfill = c['bg']
    if grad and not themed:
        defs = f'<defs><linearGradient id="g" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="{grad[0]}"/><stop offset="1" stop-color="{grad[1]}"/></linearGradient></defs>'
        bgfill = 'url(#g)'
    if mode == 'mask':
        vb, bg = '0 0 512 512', f'<rect width="512" height="512" fill="{bgfill}"/>'
    else:
        vb, bg = '0 0 512 512', f'<rect x="16" y="16" width="480" height="480" rx="120" fill="{bgfill}"/>'
    art = fn(c)
    sh = SHIFT.get(fn.__name__)
    if sh: art = f'<g transform="translate({sh[0]} {sh[1]})">{art}</g>'
    return f'<svg xmlns="http://www.w3.org/2000/svg" width="{size}" height="{size}" viewBox="{vb}">{defs}{bg}{art}</svg>'

def card(name, note, fn, pal, grad):
    big = svg(fn, pal, grad, 240)
    masks = ''
    for lab, rad in (('circle', '50%'), ('squircle', '34%'), ('rounded', '22%')):
        masks += (f'<div class="m"><div class="mk" style="border-radius:{rad}">'
                  f'{svg(fn, pal, grad, 144, "mask")}</div><span>{lab}</span></div>')
    small = ''.join(f'<div class="s">{svg(fn, pal, grad, n)}<span>{n}</span></div>' for n in (48, 32, 24))
    th = svg(fn, pal, grad, 56, 'icon', True)
    th = f'<div class="th">{th}</div>'
    return (f'<div class="card"><h2>{name}</h2><p>{note}</p>'
            f'<div class="top">{big}<div class="side"><div class="s">{th}<span>themed 56</span></div>{small}</div></div>'
            f'<div class="masks">{masks}</div></div>')

CSS = f"""
@font-face{{font-family:Outfit;src:url('{FONT}');font-weight:100 900}}
body{{margin:0;background:#5f6470;font-family:Outfit,sans-serif;width:1500px}}
.grid{{display:grid;grid-template-columns:repeat(4,1fr);gap:20px;padding:28px}}
.card{{background:#F3F4F9;border-radius:24px;padding:20px 18px 16px;color:#151A2E}}
h2{{margin:0 0 6px;font-size:21px;font-weight:600;white-space:nowrap}}
p{{margin:0 0 14px;font-size:12.5px;line-height:1.35;color:#454b66;height:34px}}
.top{{display:flex;gap:14px}}
.side{{display:flex;flex-direction:column;gap:7px;align-items:center;justify-content:space-between}}
.s{{display:flex;flex-direction:column;align-items:center;gap:2px}}
.s span,.m span{{font-size:10px;color:#6b7190}}
.th{{width:56px;height:56px;border-radius:50%;background:#2E3561;overflow:hidden}}
.th svg{{display:block;margin:0}}
.masks{{display:flex;gap:12px;margin-top:14px;justify-content:space-between}}
.m{{display:flex;flex-direction:column;align-items:center;gap:3px}}
.mk{{width:96px;height:96px;overflow:hidden}}
.mk svg{{display:block;margin:-24px}}
"""

html = f'<html><head><meta charset="utf-8"><style>{CSS}</style></head><body><div class="grid">' + \
       ''.join(card(*v) for v in V) + '</div></body></html>'
hp = os.path.join(D, '_page.html')
open(hp, 'w').write(html)
with sync_playwright() as p:
    b = p.chromium.launch()
    pg_ = b.new_page(viewport={'width': 1500, 'height': 900}, device_scale_factor=1.5)
    pg_.goto('file://' + hp)
    pg_.evaluate('document.fonts.ready')
    pg_.wait_for_timeout(400)
    pg_.screenshot(path=os.path.join(D, 'e5-options.png'), full_page=True)
    b.close()
os.remove(hp)
