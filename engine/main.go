// SPDX-License-Identifier: GPL-3.0-only
package main

import "C"
import (
    "context"
    "encoding/json"
    "fmt"
    "strings"
    "sync"
    "time"
    "unsafe"

    "github.com/metacubex/mihomo/config"
    "github.com/metacubex/mihomo/common/convert"
    M "github.com/metacubex/mihomo/constant"
    "github.com/metacubex/mihomo/hub/executor"
    tun "github.com/metacubex/mihomo/listener/sing_tun"
    "github.com/metacubex/mihomo/tunnel"
    "github.com/metacubex/mihomo/tunnel/statistic"
    "go.yaml.in/yaml/v3"
)

type Node = map[string]any
var mu sync.Mutex
var listener *tun.Listener
var active M.Proxy

func stop() {
    tunnel.OnSuspend()
    active=nil
    if listener!=nil {
        listener.Close()
        listener=nil
    }
    statistic.DefaultManager.Range(func(t statistic.Tracker)bool{t.Close();return true})
}

func start(data []byte, fd int) string {
    stop()
    var req struct { Dir string; Proxy Node }
    if json.Unmarshal(data,&req)!=nil || fd<=0 || req.Dir=="" {return "input"}
    p:=req.Proxy
    if !allowed(p) {return "unsupported"}
    p["name"]="LP1"
    M.SetHomeDir(req.Dir)
    settings:=Node{
        "mode":"global", "ipv6":true, "log-level":"silent", "find-process-mode":"off",
        "profile":Node{"store-selected":false,"store-fake-ip":false},
        "proxies":[]Node{p},
        "dns":Node{"enable":true,"use-hosts":false,"use-system-hosts":false,
            "enhanced-mode":"redir-host","ipv6":true,
            "nameserver":[]string{"https://1.1.1.1/dns-query#LP1","https://8.8.8.8/dns-query#LP1"},
            "fallback":[]string{}},
        "tun":Node{"stack":"gvisor","auto-route":false,"auto-detect-interface":false,
            "file-descriptor":fd,"mtu":1400,"dns-hijack":[]string{"any:53","tcp://any:53"}},
    }
    raw,err:=yaml.Marshal(settings)
    if err!=nil{return "marshal"}
    cfg,err:=config.Parse(raw)
    if err!=nil{return "config"}
    selected:=cfg.Proxies["LP1"]
    if selected==nil{return "node"}
    // No selector, cached fallback, imported rules or provider can choose DIRECT.
    cfg.Proxies["GLOBAL"]=selected
    t:=cfg.General.Tun
    t.Enable=true
    cfg.General.Tun.Enable=false
    executor.ApplyConfig(cfg,true)
    l,err:=tun.New(t,tunnel.Tunnel)
    if err!=nil {stop();return "tun: "+err.Error()}
    listener=l
    active=selected
    return "ok"
}

func allowed(n Node) bool {
    switch n["type"] {
    case "ss","ssr","vmess","vless","trojan","http","socks5","hysteria2","tuic","anytls":
    default:return false
    }
    for key:=range n {
        switch strings.ToLower(key) {
        case "dialer-proxy","interface-name","routing-mark","private-key","certificate","ca","ca-str","provider-name":
            return false
        }
    }
    s,_:=n["server"].(string)
    name,_:=n["name"].(string)
    return s!="" && name!="" && len(name)<=256 && n["port"]!=nil
}

func run(op,fd int,b []byte) string {
    if op==1 {
        var doc struct{ Proxies []Node `yaml:"proxies"` }
        if yaml.Unmarshal(b,&doc)!=nil || len(doc.Proxies)==0 {
            doc.Proxies,_=convert.ConvertsV2Ray(b)
        }
        list:=[]Node{}
        for _,n:=range doc.Proxies {
            if allowed(n) {list=append(list,n)}
            if len(list)>2000{return "count"}
        }
        out,err:=json.Marshal(list)
        if err!=nil || len(out)>8<<20 {return "size"}
        return string(out)
    }
    mu.Lock()
    defer mu.Unlock()
    switch op {
    case 2:return start(b,fd)
    case 3:stop();return "ok"
    case 4:
        if active==nil{return "offline"}
        ctx,cancel:=context.WithTimeout(context.Background(),6*time.Second)
        defer cancel()
        ms,err:=active.URLTest(ctx,"https://www.gstatic.com/generate_204",nil)
        if err!=nil{return "unreachable"}
        return fmt.Sprint(ms)
    }
    return "unknown"
}

//export dispatch
func dispatch(op,fd C.int,data *C.char,size C.int)(out *C.char) {
    defer func(){if recover()!=nil{out=C.CString("internal")}}()
    return C.CString(run(int(op),int(fd),C.GoBytes(unsafe.Pointer(data),size)))
}
func main(){}
