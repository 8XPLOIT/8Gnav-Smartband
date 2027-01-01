import re, json, pathlib
def edit(path, fn):
    p = pathlib.Path(path); p.write_text(fn(p.read_text()))

def style(s):
    head, css = s.split('<style', 1)
    k = {'left':1.75,'width':1.75,'top':0.98,'height':0.98,'font-size':1.5,'line-height':1.5}
    css = re.sub(r'(?<![\w-])(left|width|top|height|font-size|line-height): (\d+)px',
                 lambda m: f'{m[1]}: {round(int(m[2])*k[m[1]])}px', css)
    extra = '''.topcard { height: 170px; }
.turnarrow { left: 16px; top: 12px; width: 88px; height: 88px; }
.dist { top: 30px; height: 56px; font-size: 46px; line-height: 56px; }
.instr { top: 104px; height: 44px; font-size: 20px; line-height: 22px; }
.sub { top: 148px; height: 20px; font-size: 16px; line-height: 20px; }
.botcard { top: 432px; height: 48px; }
.foot-left { height: 48px; line-height: 48px; font-size: 18px; }
.foot-right { height: 48px; line-height: 48px; font-size: 18px; }
.idle-hint { height: 130px; }
.arrive-hint { height: 100px; }
.exitbtn { height: 48px; border-radius: 24px; top: 400px; }
'''
    return head + '<style' + css.replace('</style>', extra + '</style>')

edit('watchapp/src/pages/index/index.ux', style)
edit('watchapp/src/manifest.json', lambda s: s.replace('"designWidth": 192', '"designWidth": 336'))
edit('app/src/main/java/com/bangunweb/mibandpro/WatchMapRenderer.kt',
     lambda s: s.replace('val w = 192', 'val w = 336').replace('val h = 490', 'val h = 480'))
