"""Settled reference states after the exercised flow; never overwrites originals."""
from native import adb,tap
from pathlib import Path
import time,json
OUT=Path('E:/Codex/App UI Reference/sir-kg/2026-12-04-0.1.0-parity/android')
def shot(name):
    time.sleep(2)
    dest=OUT/(name+'.png')
    if dest.exists():raise RuntimeError('Refusing to overwrite '+str(dest))
    dest.write_bytes(adb('exec-out','screencap','-p'));print('Captured settled',name,flush=True)
def back():adb('shell','input','keyevent','4');time.sleep(1)
shot('14b-exercise-records-settled');back();tap('Workouts');tap('Edit Upper A');shot('02b-workout-editor-settled')
tap('Bench press settings');shot('05b-exercise-menu-settled');back();tap('Add exercise');shot('07b-exercise-chooser-settled');tap('Done')
adb('shell','input','swipe','950','435','200','435','400');shot('15-native-swipe-delete');tap('Undo');shot('16-native-swipe-undo')
back();tap('History');shot('11b-history-settled');tap('History options');shot('12b-history-export-menu-settled');back();tap('Exercises');shot('13b-exercise-catalogue-settled')
b=json.loads(adb('exec-out','run-as','dev.kalle.training','cat','files/training.json'));assert len(b['workouts'][0]['exercises'][0]['sets'])==3
print('Settled menu/editor references and native swipe/Undo verified.',flush=True)
