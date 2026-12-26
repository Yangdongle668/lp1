"""Test LP1's actual system setup wizard on a disposable emulator."""
import subprocess,glob,time,os,re,xml.etree.ElementTree as ET
def adb(*args):
    return subprocess.check_output(['adb',*args],text=True).strip()
def sh(cmd):
    return adb('shell',cmd)
assert sh('getprop ro.kernel.qemu')=='1'
app='io.github.yangdongle668.lp1'
os.makedirs('screens',exist_ok=True)
def snap(name):
    with open('screens/'+name+'.png','wb') as f:
        subprocess.run(['adb','exec-out','screencap','-p'],stdout=f,check=True)
print(adb('install','--user','0',glob.glob('build/outputs/apk/debug/*.apk')[0]))
sh('wm size 1080x2400')
sh('wm density 340')
time.sleep(7)
print(sh('am start -W --user 0 -n '+app+'/.MainActivity'))
time.sleep(2)
snap('personal')
for i in range(27):
    time.sleep(2)
    sh('uiautomator dump /sdcard/w.xml')
    nodes=list(ET.fromstring(sh('cat /sdcard/w.xml')).iter('node'))
    print([x.get('text') for x in nodes if x.get('text')][:10])
    if any("Can't set up" in n.get('text','') for n in nodes):
        print(sh("logcat -d | grep -Ei 'provision|devicepolicy|SetupActivity' | grep -Ev 'WindowManager|AconfigPackage|InsetsController|BackInvoked|graphics|SurfaceFlinger|ViewRootImpl' | tail -100"))
        raise RuntimeError("system provisioning refused")
    owners=sh('dpm list-owners')
    if app in owners and any(n.get('text') in ('传送到工作区','节点与订阅') for n in nodes):
        print(owners)
        break
    for n in nodes:
        if n.get('package') not in (app,'com.android.managedprovisioning','com.google.android.managedprovisioning','android','com.google.android.setupwizard','com.android.settings'):continue
        if n.get('text','').lower() in ('创建工作资料','进入系统设置','accept & continue','accept and continue','agree','continue','accept','next','done','finish','set up','got it','agree & continue','agree and continue'):
            a,b,c,d=map(int,re.findall(r'\d+',n.get('bounds')))
            sh('input tap %d %d'%((a+c)//2,(b+d)//2))
            break
    if i==6: snap('wizard')
else:
    snap('failed')
    print(sh("logcat -d | grep -Ei 'ManagedProvisioning|provisioning failed|LP1.*failed' | tail -30"))
    raise RuntimeError('System provisioning incomplete')
profile=next(int(x) for x in re.findall(r'UserInfo\{(\d+):',sh('pm list users')) if int(x)>0)
if int(sh('getprop ro.build.version.sdk'))>=36:
    # A provisioned Android 16 profile denies shell commands targeting the work user.
    # Observe the system VPN manager from the parent without changing debug policy.
    time.sleep(6)
    assert 'User %d: admin=%s/.Admin,ProfileOwner'%(profile,app) in owners
    dump=sh('dumpsys vpn_management')
    print('VPN manager',dump[:2600])
    services=sh('dumpsys activity services '+app)
    assert 'u%d '%profile in services and 'OfflineVpn' in services,services[:1400]
    print('PASS Android wizard created profile and started work VPN service')
else:
    sh('am start -W --user %d -n %s/.MainActivity'%(profile,app))
    time.sleep(4)
    snap('work')
    assert app in sh('settings --user %d get secure always_on_vpn_app'%profile)
    assert '1'==sh('settings --user %d get secure always_on_vpn_lockdown'%profile)
    print('PASS wizard created work profile and enabled VPN lockdown')

# Launch from the personal app exactly as a user without a work launcher would.
sh('am start -W --user 0 -n '+app+'/.MainActivity')
for attempt in range(8):
    time.sleep(2)
    top=sh("dumpsys activity activities | grep -Ei 'topResumedActivity|mResumedActivity|ResumedActivity:' | head -6")
    print('Active user',top)
    if attempt>0 and ('u%d %s/.MainActivity'%(profile,app)) in top:
        print('PASS system confirmed work user LP1 resumed after personal button tap')
        snap('work-entry')
        break
    sh('uiautomator dump /sdcard/w.xml')
    nodes=list(ET.fromstring(sh('cat /sdcard/w.xml')).iter('node'))
    texts=[n.get('text') for n in nodes if n.get('text')]
    print('Profile navigation',texts[:6])
    if '我的工作空间' in texts and '节点与订阅' in texts:
        print('PASS personal LP1 opened work LP1 without launcher icon')
        snap('work-entry')
        break
    for node in nodes:
        if node.get('text')=='打开工作区 LP1' and node.get('package')==app:
            a,b,c,d=map(int,re.findall(r'\d+',node.get('bounds')))
            sh('input tap %d %d'%((a+c)//2,(b+d)//2))
            break
else:
    print(sh("logcat -d | grep -Ei 'CrossProfile|lp1/.MainActivity|SecurityException' | tail -24"))
    raise RuntimeError('Cross-profile UI launch failed')
