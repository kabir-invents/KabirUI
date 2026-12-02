"""ADB wrapper that refuses every target except a verified emulator."""
import os, shutil, subprocess, sys
from pathlib import Path
adb = Path(shutil.which('adb') or (str(Path(os.environ['ANDROID_HOME']) / 'platform-tools' / ('adb.exe' if os.name == 'nt' else 'adb')) if os.environ.get('ANDROID_HOME') else 'adb'))
serial,*arguments=sys.argv[1:]
if not serial.startswith('emulator-'):raise SystemExit('Refusing a physical device')
check=subprocess.run([str(adb),'-s',serial,'shell','getprop','ro.kernel.qemu'],capture_output=True,text=True,timeout=15)
if check.returncode or check.stdout.strip()!='1':raise SystemExit('Target is not a verified emulator')
raise SystemExit(subprocess.run([str(adb),'-s',serial,*arguments]).returncode)
