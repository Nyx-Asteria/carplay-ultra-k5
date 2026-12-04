#!/usr/bin/env python3
"""Render approved NCPU icon and tile without generative imagery."""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont
root=Path(__file__).resolve().parent
S=1024/100
im=Image.new("RGBA",(1024,1024))
d=ImageDraw.Draw(im)
blue="#859de3"
purple="#b49af2"
def b(x,y,w,h): return tuple(round(v*S) for v in (x,y,x+w,y+h))
def rect(x,y,w,h,r,fill=None,outline=None,width=1):
    d.rounded_rectangle(b(x,y,w,h),radius=round(r*S),fill=fill,outline=outline,width=round(width*S))
def line(points,color,width):
    q=[(round(x*S),round(y*S)) for x,y in points]
    d.line(q,fill=color,width=round(width*S),joint="curve")
    for x,y in points:
        d.ellipse(b(x-width/2,y-width/2,width,width),fill=color)
rect(4,22,92,56,7,outline=blue,width=3.5)
for x in (20,80): line([(x,29),(x,71)],blue,1.8)
for x in (12,88):
    line([(x-3.5,37),(x,33),(x+3.5,37)],"#e99b8b",2.8)
    line([(x-3.5,63),(x,67),(x+3.5,63)],blue,2.8)
    line([(x-2.5,50),(x+2.5,50)],purple,2.8)
for r in range(2):
    for c in range(3):
        rect(29+c*16,34+r*19,10,12,2.8,fill=blue if (r+c)%2==0 else purple)
icon=im.resize((256,256),Image.Resampling.LANCZOS)
icon.save(root/"icon.png")
tile=Image.new("RGBA",(600,200),"#191b21")
tile.alpha_composite(icon.resize((176,176),Image.Resampling.LANCZOS),(12,12))
draw=ImageDraw.Draw(tile)
font=ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf",49)
draw.text((196,76),"Nyx CarPlay",font=font,anchor="lm",fill="#f2f2f2")
draw.text((196,130),"Ultra",font=font,anchor="lm",fill="#f2f2f2")
tile.convert("RGB").save(root/"tile.png")
