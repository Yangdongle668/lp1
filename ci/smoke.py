"""Disposable Android emulator only. No personal devices."""
import glob, http.server, re, subprocess, threading, time, xml.etree.ElementTree as ET

def adb(*args):
    return subprocess.check_output(['adb', *map(str,args)], text=True).strip()

def sh(*args):
    return adb('shell',*args)

assert sh('getprop','ro.kernel.qemu')=='1'
app='io.github.yangdongle668.lp1'
probe='test.lp1.probe'
server=http.server.HTTPServer(('127.0.0.1',18081),http.server.SimpleHTTPRequestHandler)
threading.Thread(target=server.serve_forever,daemon=True).start()

import socketserver
class DatagramEcho(socketserver.BaseRequestHandler):
    def handle(self):
        data, sock=self.request
        if data==bytes([45,12,33]):
            sock.sendto(data,self.client_address)
udp=socketserver.UDPServer(('127.0.0.1',18083),DatagramEcho)
threading.Thread(target=udp.serve_forever,daemon=True).start()

# A local HTTP CONNECT fixture that never relays to the Internet.
class Fixture(http.server.BaseHTTPRequestHandler):
    hits=0
    def do_CONNECT(self):
        if self.path!='10.0.2.2:18081':
            self.send_error(403)
            return
        Fixture.hits+=1
        self.send_response_only(200,'Connection Established')
        self.end_headers()
        self.connection.settimeout(5)
        if self.rfile.readline().startswith(b'GET '):
            self.wfile.write(b'PROXY')
fixture=http.server.ThreadingHTTPServer(('127.0.0.1',18082),Fixture)
threading.Thread(target=fixture.serve_forever,daemon=True).start()

def ui(label, click=True):
    print('UI',label,flush=True)
    for _ in range(6):
        time.sleep(1)
        sh('uiautomator dump /sdcard/tree.xml')
        raw=sh('cat /sdcard/tree.xml')
        nodes=list(ET.fromstring(raw).iter('node'))
        for n in nodes:
            t=n.get('text','')
            if not click and label.startswith('LP1_') and label in t:
                if label=='LP1_TCP_CONNECTED':
                    assert 'UDP_DIRECT' in t and 'SYSTEM_DEFAULT' in t,t
                else:
                    assert 'UDP_BLOCKED' in t and 'America/Los_Angeles / en-US / 34.0522,-118.2437' in t,t
                print("Transport and environment",t)
            if t==label or (label in t and (not click or label==probe)):
                if click:
                    a,b,c,d=map(int,re.findall(r'\d+',n.get('bounds')))
                    sh('input','tap',(a+c)//2,(b+d)//2)
                return
    print([x.get('text') for x in nodes if x.get('text')])
    raise RuntimeError(label)

def start(user,pkg,activity):
    print(sh('am start -W --user',user,'-n',pkg+'/.'+activity))

try:
    sh('wm size 1080x2400')
    sh('wm density 340')
    print(adb('install','--user','0',glob.glob('build/outputs/apk/debug/*.apk')[0]))
    print(adb('install','--user','0',glob.glob('probe/build/outputs/apk/debug/*.apk')[0]))
    time.sleep(8)
    for attempt in range(4):
        sh("am force-stop --user 0",probe)
        start(0,probe,'Probe')
        time.sleep(3)
        sh('uiautomator dump /sdcard/tree.xml')
        if 'LP1_TCP_CONNECTED' in sh('cat /sdcard/tree.xml'):
            print("PASS personal TCP control")
            break
    else:
        raise RuntimeError("No personal TCP control")
    result=sh('pm create-user --profileOf 0 --managed LP1')
    print(result)
    profile=int(result.split()[-1])
    assert profile>0
    print(sh('pm install-existing --user',profile,app))
    print(sh('dpm set-profile-owner --user',profile,app+'/.Admin'))
    print(sh('am start-user -w',profile))
    time.sleep(3)
    start(profile,app,'MainActivity')
    ui('检查并启用离线锁定')
    ui('系统已确认',False)
    start(0,app,'MainActivity')
    ui('从已安装应用复制')
    ui(probe)
    ui('SHA-256',False)
    for user in (0,profile):
        print(sh('cmd package query-activities --user',user,'--brief -a',app+'.COPY -c android.intent.category.DEFAULT'))
    ui('2   传送到工作区')
    time.sleep(2)
    sh('uiautomator dump /sdcard/tree.xml')
    for n in ET.fromstring(sh('cat /sdcard/tree.xml')).iter('node'):
        if n.get('text','').lower() in ('open','continue','打开','继续') and n.get('package')=='android':
            a,b,c,d=map(int,re.findall(r'\d+',n.get('bounds')))
            sh('input','tap',(a+c)//2,(b+d)//2)
            break
    ui('接收')
    ui('SHA-256',False)
    # Set only the test profile's installer app-op on the disposable emulator.
    # The local profile restriction and package installer dialogs still apply.
    print(sh('cmd appops set --user',profile,app,'REQUEST_INSTALL_PACKAGES allow'))
    ui('安装到工作资料')
    ui('安装')
    for i in range(9):
        time.sleep(2)
        if probe in sh('pm list packages --user',profile,probe):
            break
        sh('uiautomator dump /sdcard/tree.xml')
        nodes=list(ET.fromstring(sh('cat /sdcard/tree.xml')).iter('node'))
        print('Installer UI',[(n.get('package'),n.get('text')) for n in nodes if n.get('text')])
        for n in nodes:
            pkg=n.get('package')
            text=n.get('text','').lower()
            if pkg in ('com.android.packageinstaller','com.google.android.packageinstaller') and text in ('install','update','settings','continue'):
                a,b,c,d=map(int,re.findall(r'\d+',n.get('bounds')))
                sh('input','tap',(a+c)//2,(b+d)//2)
                break
            if pkg=='com.android.settings' and n.get('class')=='android.widget.Switch':
                if n.get('checked')=='true':
                    sh('input keyevent BACK')
                    break
                a,b,c,d=map(int,re.findall(r'\d+',n.get('bounds')))
                sh('input','tap',(a+c)//2,(b+d)//2)
                break
            if pkg==app and text=='安装到工作资料' and i>0:
                ui('安装到工作资料')
                ui('安装')
                break
    assert probe in sh('pm list packages --user',profile,probe)
    print("PASS installed in work profile")
    time.sleep(2)
    sh('uiautomator dump /sdcard/tree.xml')
    if '离线启动' not in sh('cat /sdcard/tree.xml'):
        start(profile,app,'MainActivity')
    assert 'Success' in sh('pm uninstall --user 0',probe)
    assert probe not in sh('pm list packages --user 0',probe)
    ui('运行环境与自动启动')
    ui('美西测试环境')
    ui('完成')
    ui('离线启动')
    ui('LP1_TCP_BLOCKED',False)
    print(sh('pm install-existing --user 0',probe))
    start(0,probe,'Probe')
    ui('LP1_TCP_CONNECTED',False)
    print('PASS work copy after uninstall and TCP isolation')
    start(profile,app,'MainActivity')
    ui('节点与订阅')
    ui('粘贴节点或 YAML')
    time.sleep(1)
    sh('uiautomator dump /sdcard/tree.xml')
    editor=next(n for n in ET.fromstring(sh('cat /sdcard/tree.xml')).iter('node') if n.get('class')=='android.widget.EditText')
    a,b,c,d=map(int,re.findall(r'\d+',editor.get('bounds')))
    if editor.get('focused')!='true':
        sh('input','tap',(a+c)//2,(b+d)//2)
    time.sleep(1)
    sh('input text http://10.0.2.2:18082')
    sh('uiautomator dump /sdcard/tree.xml')
    print('Fixture input',[n.get('text') for n in ET.fromstring(sh('cat /sdcard/tree.xml')).iter('node') if n.get('class')=='android.widget.EditText'])
    ui('读取')
    ui('10.0.2.2:18082  ·  http')
    time.sleep(4)
    sh('uiautomator dump /sdcard/tree.xml')
    print('VPN status',[n.get('text') for n in ET.fromstring(sh('cat /sdcard/tree.xml')).iter('node') if n.get('text')])
    def work_test(expected):
        sh('am force-stop --user',profile,probe)
        start(profile,probe,'Probe')
        ui(expected,False)
    work_test('LP1_VIA_PROXY')
    assert Fixture.hits>0
    print('PASS HTTP CONNECT traversed the selected node')
    fixture.shutdown()
    fixture.server_close()
    work_test('LP1_TCP_BLOCKED')
    sh('am force-stop --user 0',probe)
    start(0,probe,'Probe')
    ui('LP1_TCP_CONNECTED',False)
    print('PASS unavailable node blocked only work traffic')
    sh('am force-stop --user',profile,app)
    work_test('LP1_TCP_BLOCKED')
    print('PASS lockdown after VPN force-stop')
except Exception:
    print(sh("logcat -d -t 1500 | grep -E 'lp1|AndroidRuntime|panic|fatal|tun|VpnManager' | tail -100"))
    raise
