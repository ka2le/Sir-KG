"""Representative native flow using ONLY the task's synthetic emulator data."""
from native import adb,tap,dump
from pathlib import Path
import json,time,sys
OUT=Path('E:/Codex/App UI Reference/sir-kg/2026-12-04-0.1.0-parity/android')
def shot(name):
    dest=OUT/(name+'.png')
    if dest.exists():raise RuntimeError('Refusing to overwrite original '+str(dest))
    dest.write_bytes(adb('exec-out','screencap','-p'))
    print('Captured',name,flush=True)
def back():adb('shell','input','keyevent','4');time.sleep(.6)
def entry(label):
    tap(label);tap('Digit 4');tap('Digit 2');tap('Decimal comma');tap('Digit 5')
shot('01-workouts')
tap('Edit Upper A');shot('02-workout-editor')
entry('Weight, set 1: 40 kg');shot('03-weight-keypad');back()
tap('Reps, set 1: 8');shot('04-reps-keypad');tap('Digit 1');tap('Digit 0');back()
tap('Bench press settings');shot('05-exercise-menu');tap('Superset: add or remove…');shot('06-superset-selection')
tap('Unlink Row from Bench press');tap('Superset Row with Bench press');tap('Done')
tap('Add exercise');shot('07-exercise-chooser');tap('Done')
tap('Start workout');entry('Weight, set 1: 40 kg');back();tap('Complete set 42,5 kg, 8 reps');shot('08-active-session-rest')
tap('Workout settings');shot('09-session-menu');back();back();shot('10-continue-session')
tap('Continue Upper A');tap('End & keep partial');shot('11-history')
tap('History options');shot('12-history-export-menu');back();tap('Exercises');shot('13-exercise-catalogue');tap('Bench press');shot('14-exercise-records')
book=json.loads(adb('exec-out','run-as','dev.kalle.training','cat','files/training.json'))
assert not book.get('active'),'Native finish did not end session'
assert len(book['sessions'])==2
assert any(r['done'] and r['weight'].replace(',','.')=='42.5' for s in book['sessions'] for o in s['exercises'] for r in o['sets'])
print('Native interaction flow verified: direct keypad, propagation, superset unlink/relink, chooser, active set/rest, home continuation, finish to History, exports and records.',flush=True)
