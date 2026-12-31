import os,re,subprocess,sys
D=os.path.join(os.path.dirname(os.path.abspath(__file__)),'../app/src/main/res/drawable/')
CY,VI,TI,OB,GR,ST='#16C8E8','#8065F5','#C5D0DC','#090D14','#171F2B','#263342'
def lin(x1,y1,x2,y2,*c): return ('g',x1,y1,x2,y2,c)
def rr(x,y,w,h,r): return f'M{x+r},{y}h{w-2*r}a{r},{r} 0 0 1 {r},{r}v{h-2*r}a{r},{r} 0 0 1 -{r},{r}h-{w-2*r}a{r},{r} 0 0 1 -{r},-{r}v-{h-2*r}a{r},{r} 0 0 1 {r},-{r}z'
def ci(x,y,r): return f'M{x-r},{y}a{r},{r} 0 1 0 {2*r},0a{r},{r} 0 1 0 -{2*r},0z'
F=lambda d,c:('f',d,c)
S=lambda d,c,w=2.8,cap='round',j='round':('s',d,c,w,cap,j)
TILE={'dark':('#35475B','#131B26','#73879C','#263342'),'cyan':('#34DDF7','#0A7F9B','#A5F2FF','#0A6378'),'violet':('#9E8BFF','#5238C4','#CFC6FF','#3F2AA0'),'titan':('#E3EAF1','#8D9FB2','#FFFFFF','#6C7F93')}
def tile(k):
    a,b,c,d=TILE[k]
    return [F(rr(3,3,42,42,11),lin(24,3,24,45,a,b)),S(rr(3.6,3.6,40.8,40.8,10.4),lin(24,3,24,45,c,d),1.1)]
W,K='#FFFFFF','#0F1722'
XE=lin(38,9,38,39,CY,VI); XD=lin(10,9,10,39,'#F2F6FA','#7F92A6')
def simbolo(s=1,ox=0,oy=0,w=6.2,l=XD,r=XE,core=CY):
    p=lambda x,y:f'{round(ox+x*s,2)},{round(oy+y*s,2)}'
    def g(c): return c if isinstance(c,str) else ('g',ox+c[1]*s,oy+c[2]*s,ox+c[3]*s,oy+c[4]*s,c[5])
    o=[S(f'M{p(9.5,8)}L{p(20.2,24)}L{p(9.5,40)}',g(l),w*s,'butt','miter'),S(f'M{p(38.5,8)}L{p(27.8,24)}L{p(38.5,40)}',g(r),w*s,'butt','miter')]
    return o
def pasta(g=()): return [F('M4,12a3.5,3.5 0 0 1 3.5,-3.5h10.2l4.3,4.5h18.500a3.500,3.500 0 0 1 3.500,3.500v6H4z','#0A6076'),F(rr(4,16,40,24.5,3.6),lin(24,16,24,40.5,'#3BDDF6','#0B86A2')),S('M7.5,16.7h33','#A9F3FF',1.1)]+list(g)
def folha(g=(),c='#EEF3F8'): return [F('M10.500,7.500a3.500,3.500 0 0 1 3.500,-3.500h14.500l9.500,9.500v27a3.500,3.500 0 0 1 -3.500,3.500h-20.500a3.500,3.500 0 0 1 -3.500,-3.500z',lin(24,4,24,44,'#F4F8FB','#B3C1D0')),F('M28.500,4l9.500,9.500h-7a2.500,2.500 0 0 1 -2.500,-2.500z','#8296AB')]+list(g)
ctl='M15.500,16.500h17a8,8 0 0 1 7.700,6l1.400,6.500a4.600,4.600 0 0 1 -8,4l-2.900,-3.500h-13.400l-2.900,3.500a4.600,4.600 0 0 1 -8,-4l1.400,-6.500a8,8 0 0 1 7.700,-6z'
I={
'pc_inicio':simbolo(),
'pc_explorador':tile('cyan')+[F('M11,17a2.500,2.500 0 0 1 2.500,-2.500h6.500l3,3h11.500a2.500,2.500 0 0 1 2.500,2.500v1.500h-26z','#CFF8FF'),F(rr(11,20.5,26,14,2.5),W)],
'pc_navegador':tile('dark')+[S(ci(24,24,12.2),CY,2.6),S('M24,11.800c-7,7 -7,17.400 0,24.400c7,-7 7,-17.400 0,-24.400M12,24h24',TI,2)],
'pc_terminal':tile('dark')+[S('M13.500,16.500l8,7.500l-8,7.500',CY,3.4),S('M25,32.500h10',TI,3.4)],
'pc_editor':tile('titan')+[S('M13,16h18M13,23h12M13,30h8',"#33475C",2.8),F('M24.500,35.500l1,-5l9.500,-9.500l4,4l-9.500,9.500z',lin(24,21,39,36,CY,VI))],
'pc_downloads':tile('cyan')+[S('M24,12v14.500M17,20.500l7,7l7,-7',W,3.4),S('M13.500,34.500h21','#D8FAFF',3.4)],
'pc_visualizador':tile('violet')+[F(ci(31.5,17.5,3.4),'#E3DDFF'),F('M10.500,34.500l9,-13l7,9l3.500,-4l7.500,8z',W)],
'pc_midia':tile('violet')+[F('M18.500,14.300v19.400a1.200,1.200 0 0 0 1.800,1l16,-9.700a1.200,1.200 0 0 0 0,-2l-16,-9.700a1.200,1.200 0 0 0 -1.800,1z',W)],
'pc_calculadora':tile('titan')+[S('M17,12.500v8M13,16.500h8M27.500,16.500h8M14,28.500l6,6M20,28.500l-6,6',"#26384B",2.8),S('M27.500,29h8M27.500,34h8','#0A7F9B',2.8)],
'pc_aplicativos':tile('dark')+[F(rr(12,12,10.5,10.5,3),CY),F(rr(25.5,12,10.5,10.5,3),TI),F(rr(12,25.5,10.5,10.5,3),TI),F(rr(25.5,25.5,10.5,10.5,3),VI)],
'pc_monitor':tile('dark')+[S('M10,26h5l3.500,-9l5.500,17l4.500,-12l2.500,4h7',CY,3)],
'pc_diagnostico':tile('dark')+[S(rr(15,15,18,18,3.5),TI,2.4),F(rr(20,20,8,8,1.8),lin(20,20,28,28,CY,VI)),S('M19.500,10v3M24,10v3M28.500,10v3M19.500,35v3M24,35v3M28.500,35v3M10,19.500h3M10,24h3M10,28.500h3M35,19.500h3M35,24h3M35,28.500h3',CY,2)],
'pc_perifericos':tile('dark')+[S(rr(9.5,15.5,29,17,4),TI,2.4),S('M15,21h0.100M21,21h0.100M27,21h0.100M33,21h0.100',CY,3.4),S('M17,27.500h14',VI,3)],
'pc_jogos':tile('violet')+[F(ctl,W),S('M17.500,20.500v6M14.500,23.500h6','#5238C4',2.4),F(ci(29.5,25.3,1.8),'#0A9BB8'),F(ci(33.3,21.8,1.8),'#5238C4')],
'pc_loja':tile('dark')+[S('M18.500,19v-2.500a5.500,5.500 0 0 1 11,0v2.500',TI,2.6),F('M13.500,18.500h21l1.500,15a3,3 0 0 1 -3,3h-18a3,3 0 0 1 -3,-3z',CY),F('M21.500,22.800v8.800l7.400,-4.400z',W)],
'pc_windows':tile('cyan')+[S(rr(10.5,12.5,27,23,4),W,2.6),S('M11,18.500h26',W,2.2),F('M20.800,22.300v8.800l7.600,-4.400z',W)],
'pc_linux':tile('violet')+[S('M24,11.500l11,6.200v12.600l-11,6.200l-11,-6.200v-12.600z','#E3DDFF',2.4),S('M19,20.500l4,3.500l-4,3.500M25.500,28.500h4.500',W,2.6)],
'pc_historico':tile('dark')+[S(ci(24,24,12),TI,2.6),S('M24,17v7.500l5,3.200',CY,3)],
'pc_configuracoes':tile('titan')+[S('M12,16h24M12,24h24M12,32h24',"#33475C",2.6),F(ci(29.5,16,3.7),'#0A7F9B'),F(ci(18.5,24,3.7),'#5238C4'),F(ci(27,32,3.7),'#0A7F9B')],
'pc_pc':[F(rr(3.5,6,41,28,4),lin(24,6,24,34,'#5C7086','#1B2735')),F(rr(6,8.500,36,23,2.2),lin(6,8,42,32,'#0D2A3A','#1C1840'))]+simbolo(.36,15.36,11.36)+[F('M20,34h8l1.800,5h-11.600z','#7F92A6'),F(rr(14,39,20,3.2,1.6),TI)],
'pc_celular':[F(rr(13,3.5,22,41,5),lin(24,3.5,24,44.5,'#7F92A6','#2B394A')),F(rr(15,6,18,36,3),lin(15,6,33,42,'#0D3A4C','#2A2163')),S('M21.500,38.500h5',TI,1.8)]+simbolo(.26,17.76,16),
'pc_lixeira':[F('M11,16h26l-2.500,24.600a3.200,3.200 0 0 1 -3.200,2.900h-14.600a3.200,3.200 0 0 1 -3.200,-2.900z',lin(24,16,24,43,'#5C7086','#263342')),F(rr(8,10.5,32,5,2.2),lin(8,10,40,10,'#EEF3F8','#8D9FB2')),S('M19.500,10v-2.500a1.500,1.500 0 0 1 1.500,-1.500h6a1.500,1.500 0 0 1 1.500,1.500v2.500',TI,2.2),S('M19.500,22l0.800,15M24,22v15M28.500,22l-0.800,15',TI,2)],
'pc_lixeira_cheia':[F('M13,11.500l5,-7.500l7,3.500l6,-3.500l4,7.500z',W),F('M22,11.500l4,-6l6,6z','#8FE9FA'),F('M11,16h26l-2.500,24.600a3.200,3.200 0 0 1 -3.200,2.900h-14.600a3.200,3.200 0 0 1 -3.200,-2.900z',lin(24,16,24,43,'#5C7086','#263342')),F(rr(8,11,32,5,2.2),lin(8,10,40,10,'#EEF3F8','#8D9FB2')),S('M19.500,22l0.800,15M24,22v15M28.500,22l-0.800,15',CY,2)],
'pc_pasta':pasta(),
'pc_pasta_documentos':pasta([S('M16,24.500h16M16,29.500h16M16,34.500h9',W,2.6)]),
'pc_pasta_downloads':pasta([S('M24,21.500v11M19,28l5,5l5,-5',W,3)]),
'pc_pasta_imagens':pasta([F('M12.500,35.500l7,-9.500l5.500,7l3,-3.500l6,6z',W),F(ci(31,24,2.3),W)]),
'pc_pasta_musica':pasta([S('M20,34v-10l9.500,-2.200v10',W,2.4),F(ci(17.6,34,2.6),W),F(ci(27.1,31.8,2.6),W)]),
'pc_pasta_videos':pasta([F('M19.500,21.800v13l11,-6.500z',W)]),
'pc_arquivo':folha(),
'pc_arquivo_texto':folha([S('M16,21h16M16,27h16M16,33h10','#5C7086',2.4)]),
'pc_arquivo_codigo':folha([S('M20,22.500l-5,5l5,5M28,22.500l5,5l-5,5','#5238C4',2.8)]),
'pc_arquivo_audio':folha([S('M21,34v-11l9,-2v11','#5238C4',2.4),F(ci(19,34,2.6),'#5238C4'),F(ci(28,32,2.6),'#5238C4')]),
'pc_arquivo_imagem':folha([F(rr(15,20,18,16,2),'#0B86A2'),F('M16,34.500l5.500,-7l4,4.500l2.500,-2.500l4,5z',W)]),
'pc_arquivo_video':folha([F(rr(14.5,21,19,15,2.4),'#263342'),F('M22,24.500v8l7,-4z',CY)]),
'pc_arquivo_pdf':folha([F(rr(8,24,24,12,2.4),'#D0453A'),S('M12.700,33v-6h2.500a1.700,1.700 0 0 1 0,3.500h-2.500M18.700,27v6h1.500a3,3 0 0 0 0,-6zM25.500,33v-6h3.200M25.500,30h2.500',W,1.5)]),
}
def cor(c,n,defs):
    if isinstance(c,str): return c
    i=f'g{n}{len(defs)}'; _,a,b,x,y,cs=c
    defs.append(f'<linearGradient id="{i}" gradientUnits="userSpaceOnUse" x1="{a}" y1="{b}" x2="{x}" y2="{y}">'+''.join(f'<stop offset="{k/(len(cs)-1)}" stop-color="{q}"/>' for k,q in enumerate(cs))+'</linearGradient>')
    return f'url(#{i})'
def svg(o,n,vb=48):
    d=[];b=''
    for p in o:
        if p[0]=='f': b+=f'<path d="{p[1]}" fill="{cor(p[2],n,d)}"/>'
        else: b+=f'<path d="{p[1]}" fill="none" stroke="{cor(p[2],n,d)}" stroke-width="{p[3]}" stroke-linecap="{p[4]}" stroke-linejoin="{p[5]}" stroke-miterlimit="8"/>'
    return f'<defs>{"".join(d)}</defs>{b}'
def xml(o,vb=48,dp=None):
    g=any(not isinstance(p[2],str) for p in o)
    t='<vector xmlns:android="http://schemas.android.com/apk/res/android"'+('\n    xmlns:aapt="http://schemas.android.com/aapt"' if g else '')+f'\n    android:width="{dp or vb}dp" android:height="{dp or vb}dp" android:viewportWidth="{vb}" android:viewportHeight="{vb}">\n'
    for p in o:
        a='fillColor' if p[0]=='f' else 'strokeColor'
        at=f'android:pathData="{p[1]}"'
        if p[0]=='s': at+=f' android:strokeWidth="{p[3]}" android:strokeLineCap="{p[4]}" android:strokeLineJoin="{p[5]}"'+(' android:strokeMiterLimit="8"' if p[5]=='miter' else '')
        if isinstance(p[2],str): t+=f'    <path {at} android:{a}="{p[2]}" />\n'
        else:
            _,x1,y1,x2,y2,cs=p[2]
            t+=f'    <path {at}>\n        <aapt:attr name="android:{a}">\n            <gradient android:type="linear" android:startX="{x1:g}" android:startY="{y1:g}" android:endX="{x2:g}" android:endY="{y2:g}" android:startColor="{cs[0]}" android:endColor="{cs[1]}" />\n        </aapt:attr>\n    </path>\n'
    return t+'</vector>\n'
def grava():
    for n,o in I.items(): open(D+n+'.xml','w').write(xml(o))
    s=1.18; o=54-24*s
    open(D+'ic_frente.xml','w').write(xml(simbolo(s,o,o),108))
    open(D+'ic_frente_mono.xml','w').write(xml(simbolo(s,o,o,l='#FFFFFF',r='#FFFFFF'),108))
    open(D+'ic_fundo.xml','w').write(xml([F('M0,0h108v108H0z',lin(0,0,108,108,'#24344A','#090D14'))],108))
def folhao():
    out='';n=len(I);c=10
    for k,(m,o) in enumerate(I.items()):
        out+=f'<g transform="translate({20+k%c*108},{20+k//c*108}) scale(1.8)">{svg(o,m)}</g>'
    y=20+((n-1)//c+1)*108
    def ap(x,o,bg,nm): return f'<g transform="translate({x},{y+10})"><rect width="200" height="200" rx="46" fill="{bg}"/><g transform="translate(16,16) scale(3.5)">{svg(o,nm)}</g></g>'
    out+='<defs><linearGradient id="bgx" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#24344A"/><stop offset="1" stop-color="#090D14"/></linearGradient></defs>'
    out+=ap(20,simbolo(),'url(#bgx)','a')+ap(250,simbolo(l='#FFFFFF',r='#FFFFFF'),'#171F2B','b')+ap(480,simbolo(l='#0F1722',r='#0F1722'),'#E3EAF1','c')
    out+=f'<g transform="translate(730,{y+40}) scale(.75)">{svg(I["pc_explorador"],"q")}</g><g transform="translate(790,{y+40}) scale(.55)">{svg(I["pc_jogos"],"q2")}</g><g transform="translate(830,{y+40}) scale(.6)">{svg(simbolo(),"q3")}</g>'
    open('folha.svg','w').write(f'<svg xmlns="http://www.w3.org/2000/svg" width="1100" height="{y+230}"><rect width="100%" height="100%" fill="#0E141D"/>{out}</svg>')
    subprocess.run(['rsvg-convert','folha.svg','-o','folha.png'],check=True)
if __name__=='__main__':
    folhao()
    if 'grava' in sys.argv: grava()
