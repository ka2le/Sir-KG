"""Input/capture utility restricted to the task-owned emulator serial."""
import os,subprocess,sys,time,json,re
from pathlib import Path
import xml.etree.ElementTree as ET
ROOT=Path(__file__).resolve().parent
ADB='C:/Users/kallek/AppData/Local/Android/Sdk/platform-tools/adb.exe'
ENV={**os.environ,'ANDROID_USER_HOME':str(ROOT/'android-home')}
def adb(*args):return subprocess.check_output([ADB,'-s','emulator-5632',*args],env=ENV)
def dump():
    adb('shell','uiautomator','dump','/sdcard/sir-kg-parity.xml')
    raw=adb('exec-out','cat','/sdcard/sir-kg-parity.xml')
    (ROOT/'screen.xml').write_bytes(raw)
    return ET.fromstring(raw)
def tap(label):
    tree=dump()
    nodes=[n for n in tree.iter('node') if label in [n.get('text'),n.get('content-desc')]]
    if not nodes:nodes=[n for n in tree.iter('node') if (n.get('content-desc') or '').startswith(label)]
    if not nodes:raise RuntimeError('No node '+label+'; '+str([(n.get('text'),n.get('content-desc')) for n in tree.iter('node') if n.get('text') or n.get('content-desc')]))
    n=nodes[0];x,y,xx,yy=map(int,re.findall(r'\d+',n.get('bounds')));adb('shell','input','tap',str((x+xx)//2),str((y+yy)//2));time.sleep(.6)
if __name__=='__main__':
    cmd=sys.argv[1]
    if cmd=='tap':tap(sys.argv[2])
    elif cmd=='xy':adb('shell','input','tap',sys.argv[2],sys.argv[3]);time.sleep(.5)
    elif cmd=='back':adb('shell','input','keyevent','4');time.sleep(.5)
    elif cmd=='dump':
        tree=dump();print('\n'.join(str((n.get('text'),n.get('content-desc'),n.get('bounds'))) for n in tree.iter('node') if n.get('text') or n.get('content-desc')))
    elif cmd=='shot':Path(sys.argv[2]).write_bytes(adb('exec-out','screencap','-p'))
    elif cmd=='install':
        import shutil,hashlib
        apk=ROOT/'capture-app-debug.apk'
        shutil.copyfile(ROOT.parents[1]/'app/build/outputs/apk/debug/app-debug.apk',apk)
        print('Installed APK SHA256',hashlib.sha256(apk.read_bytes()).hexdigest(),flush=True)
        print(adb('install','-r',str(apk)).decode())
        adb('shell','am','force-stop','dev.kalle.training')
        adb('shell','run-as','dev.kalle.training','mkdir','-p','files')
        data=(ROOT/'fixture.json').read_bytes()
        subprocess.run([ADB,'-s','emulator-5632','shell','run-as','dev.kalle.training','sh','-c','"cat > files/training.json"'],input=data,env=ENV,check=True)
        adb('shell','settings','put','system','font_scale','1.0');adb('shell','cmd','uimode','night','yes')
        adb('shell','am','start','-n','dev.kalle.training/.MainActivity');time.sleep(2)
    elif cmd=='info':
        for args in [('shell','getprop','sys.boot_completed'),('shell','wm','size'),('shell','wm','density'),('shell','settings','get','system','font_scale'),('shell','getprop','ro.build.version.sdk')]:print(args,adb(*args).decode().strip())
