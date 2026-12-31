import subprocess
W,H=2560,1440; cx,cy=1510,690
def chev(d,gap,arm,esp): # vértice perto do centro
    vx=cx+d*gap; x=cx+d*arm; h=arm*1.35
    return f'M{x},{cy-h}L{vx},{cy}L{x},{cy+h}'
s=f'''<svg xmlns="http://www.w3.org/2000/svg" width="{W}" height="{H}"><defs>
<radialGradient id="b" cx="{cx}" cy="{cy}" r="1700" gradientUnits="userSpaceOnUse"><stop offset="0" stop-color="#1B2837"/><stop offset=".45" stop-color="#0F1620"/><stop offset="1" stop-color="#070A10"/></radialGradient>
<linearGradient id="m" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#3A4C60"/><stop offset=".5" stop-color="#1A2533"/><stop offset="1" stop-color="#0D141D"/></linearGradient>
<linearGradient id="m2" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#24394A"/><stop offset=".5" stop-color="#161F33"/><stop offset="1" stop-color="#1B1838"/></linearGradient>
<linearGradient id="e" gradientUnits="userSpaceOnUse" x1="0" y1="{cy-900}" x2="0" y2="{cy+900}"><stop offset=".08" stop-color="#16C8E8" stop-opacity="0"/><stop offset=".42" stop-color="#16C8E8"/><stop offset=".62" stop-color="#8065F5"/><stop offset=".95" stop-color="#8065F5" stop-opacity="0"/></linearGradient>
<linearGradient id="t" gradientUnits="userSpaceOnUse" x1="0" y1="{cy-900}" x2="0" y2="{cy+900}"><stop offset=".1" stop-color="#C5D0DC" stop-opacity="0"/><stop offset=".45" stop-color="#C5D0DC" stop-opacity=".75"/><stop offset=".9" stop-color="#C5D0DC" stop-opacity="0"/></linearGradient>
<filter id="g" x="-50%" y="-50%" width="200%" height="200%"><feGaussianBlur stdDeviation="38"/></filter><filter id="g2" x="-20%" y="-20%" width="140%" height="140%"><feGaussianBlur stdDeviation="9"/></filter></defs>
<rect width="{W}" height="{H}" fill="url(#b)"/>'''
def faixa(d,gap,esp,fill,op=1):
    k=1.55; a=1500
    vx=cx+d*gap
    return f'<path d="M{vx},{cy}L{vx+d*a},{cy-a*k}h{d*esp}L{vx+d*esp},{cy}L{vx+d*(a+esp)},{cy+a*k}h{-d*esp}z" fill="{fill}" opacity="{op}"/>'
for d in(-1,1):
    s+=faixa(d,760,240,'url(#m)',.28)+faixa(d,420,250,'url(#m)',.5)+faixa(d,70,260,'url(#m)' if d<0 else 'url(#m2)',.95)
def lin(d,g,c,w,ex='',op=1):
    vx=cx+d*g
    return f'<path d="M{vx+d*620},{cy-620*1.55}L{vx},{cy}L{vx+d*620},{cy+620*1.55}" fill="none" stroke="{c}" stroke-width="{w}" opacity="{op}" {ex}/>'
s+=lin(1,70,'url(#e)',34,'filter="url(#g)"',.55)+lin(1,70,'url(#e)',9,'filter="url(#g2)"',.8)+lin(1,70,'url(#e)',3.2)+lin(-1,70,'url(#t)',2.4)
s+=lin(1,420,'url(#e)',1.6,'',.45)+lin(-1,420,'url(#t)',1.4,'',.35)
s+='</svg>'
open('papel.svg','w').write(s)
subprocess.run(['rsvg-convert','papel.svg','-o','papel.png'],check=True)
subprocess.run(['convert','papel.png','-attenuate','.12','+noise','Gaussian','-quality','82','papel_coreline.webp'],check=True)
subprocess.run(['convert','papel.png','-resize','1280x','previa.png'])
