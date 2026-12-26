import subprocess, time, re, xml.etree.ElementTree as ET, glob
def adb(*args):
    return subprocess.check_output(['adb',*args],text=True).strip()
def shell(cmd):
    return adb('shell',cmd)
assert shell("getprop ro.kernel.qemu")=="1"
host='io.github.yangdongle668.lp1vm'
guest=host+'.guest'
for flavor in ['host','guest']:
    print(adb('install',glob.glob('build/outputs/apk/'+flavor+'/debug/*.apk')[0]))
def screen():
    time.sleep(2)
    shell('uiautomator dump /sdcard/lp.xml')
    return list(ET.fromstring(shell('cat /sdcard/lp.xml')).iter('node'))
def read():
    result=' '.join(n.get('text','') for n in screen())
    print(result[:230])
    return result
def tap(name):
    n=next(n for n in screen() if n.get('text')==name)
    x,y,w,h=map(int,re.findall(r'\d+',n.get('bounds')))
    shell('input tap %d %d'%((x+w)//2,(y+h)//2))
shell('wm size 1080x2400')
shell('wm density 340')
shell('am start -W -n '+host+'/.Home')
assert '本地虚拟机' in read()
shell('settings put global auto_time_zone 0')
shell('cmd alarm set-timezone America/Los_Angeles')
shell('cmd location set-location-enabled true')
for perm in ['ACCESS_COARSE_LOCATION','ACCESS_FINE_LOCATION']:
    shell('pm grant '+guest+' android.permission.'+perm)
shell('appops set '+guest+' android:mock_location allow')
shell('am start -W -n '+guest+'/'+host+'.Home')
assert 'America/Los_Angeles' in read()
tap('开始洛杉矶 GPS 测试')
time.sleep(5)
s=read()
assert '34.0522, -118.2437' in s and '模拟' in s and '测试运行中' in s
tap('停止 GPS 测试')
assert '测试已停止' in read()
print('PASS emulator time zone and mock GPS lifecycle')
