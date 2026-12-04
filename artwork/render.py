#!/usr/bin/env python3
"""Approved porcelain NCPU tile and standalone app squircle."""
from pathlib import Path
from io import BytesIO
from PIL import Image, ImageDraw, ImageFont
import cairosvg
root=Path(__file__).resolve().parent
S=4
glyph="""<svg xmlns="http://www.w3.org/2000/svg" width="154" height="154" viewBox="0 0 154 154">
<defs><linearGradient id="ultra" x1="0" y1="1" x2="1" y2="0"><stop stop-color="#7358F5"/><stop offset=".5" stop-color="#ED619D"/><stop offset="1" stop-color="#FF9E51"/></linearGradient></defs>
<path d="M33 116A58 58 0 1 1 121 116" fill="none" stroke="#DAD7D2" stroke-width="11" stroke-linecap="round"/>
<path d="M33 116A58 58 0 1 1 132 66" fill="none" stroke="url(#ultra)" stroke-width="11" stroke-linecap="round"/>
<path d="M77 45L102 103L77 91L52 103Z" fill="#27272B"/>
<rect x="54" y="127" width="46" height="5" rx="2.5" fill="#DAD7D2"/>
</svg>"""
def icon(size):
    return Image.open(BytesIO(cairosvg.svg2png(bytestring=glyph.encode(),output_width=size*S,output_height=size*S))).convert("RGBA")
# Continuous-corner superellipse; transparent outside the app silhouette.
def app_surface(color):
    from math import sin,cos,pi,copysign
    im=Image.new("RGBA",(1024,1024))
    d=ImageDraw.Draw(im)
    p=[]
    for i in range(721):
        t=2*pi*i/720
        c,s=cos(t),sin(t)
        p.append((512+496*copysign(abs(c)**0.5,c),512+496*copysign(abs(s)**0.5,s)))
    d.polygon(p,fill=color)
    return im
im=app_surface("#F4F2EE")
g=icon(206)
g=g.crop(g.getbbox())
im.alpha_composite(g,((im.width-g.width)//2,(im.height-g.height)//2))
im.resize((256,256),Image.Resampling.LANCZOS).save(root/"icon.png")
tile=Image.new("RGBA",(600*S,200*S),"#F4F2EE")
tile.alpha_composite(icon(154),(27*S,23*S))
layer=Image.new("RGBA",tile.size)
d=ImageDraw.Draw(layer)
for label,y,size,color,face in [
    ("Nyx CarPlay",72,47,"#27272B","DejaVuSans.ttf"),
    ("Ultra",129,72,"#555864","DejaVuSans.ttf")
]:
    f=ImageFont.truetype("/usr/share/fonts/truetype/dejavu/"+face,size*S)
    d.text((390*S,y*S),label,font=f,anchor="mm",fill=color,stroke_width=S//2 if label=="Ultra" else 0,stroke_fill=color)
b=layer.getbbox()
assert b[0]>181*S and b[2]<600*S
tile.alpha_composite(layer.crop(b),(b[0],(tile.height-(b[3]-b[1]))//2))
tile.resize((600,200),Image.Resampling.LANCZOS).convert("RGB").save(root/"tile.png")
