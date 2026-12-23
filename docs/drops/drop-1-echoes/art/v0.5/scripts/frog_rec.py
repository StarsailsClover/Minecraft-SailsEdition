from PIL import Image
def hx(h):
    h=h.lstrip('#'); return tuple(int(h[i:i+2],16) for i in (0,2,4))
RAMP=[hx(c) for c in ["#0c0912","#140f1c","#20192b","#2e233d","#413257","#5b4575","#795c96","#9c7bb8","#bfa1d4","#e4d1ed","#fbf2fc"]]
# explicit mapping from vanilla temperate frog colours
MAP={
 "#3e1905":"#1c1630",
 "#94512e":"#2e233d","#713f25":"#35294a","#864d2a":"#33274a","#a47047":"#463860",
 "#ab623d":"#5b4575","#d07444":"#795c96","#e58857":"#9c7bb8","#eaa079":"#bfa1d4",
 "#c68b55":"#9c7bb8","#d39d66":"#bfa1d4","#e3b373":"#e4d1ed","#b8b671":"#c9b9dc",
 "#ff8a8a":"#f6d9f0","#e55e5e":"#e9b7dd","#cc3e3e":"#c98fd0","#fdb6b6":"#fbf2fc",
 "#2a2a30":"#161226",
}
im=Image.open('frog_temperate.png').convert('RGBA'); p=im.load()
out=Image.new('RGBA',(48,48),(0,0,0,0)); q=out.load()
for y in range(48):
    for x in range(48):
        r,g,b,a=p[x,y]
        if a==0: continue
        key='#%02x%02x%02x'%(r,g,b)
        c=hx(MAP.get(key,'#795c96'))
        q[x,y]=c+(255,)
out.save('voidcrystal_frog.png')
out.resize((48*10,48*10),Image.NEAREST).save('voidcrystal_frog_big.png')
# also transparent-bg preview on dark tile
bg=Image.new('RGB',(48*10,48*10),(24,20,40)); t=out.resize((48*10,48*10),Image.NEAREST); bg.paste(t,(0,0),t); bg.save('voidcrystal_frog_look.png')
