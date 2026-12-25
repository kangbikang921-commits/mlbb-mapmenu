package com.crul.mapmenu

import android.app.Service
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.WindowManager
import android.webkit.WebView
import android.webkit.WebViewClient
import org.json.JSONArray
import org.json.JSONObject

class OverlayService : Service() {
    private lateinit var wm: WindowManager
    private lateinit var web: WebView
    private val h = Handler(Looper.getMainLooper())
    private val tick = object : Runnable {
        override fun run() { push(); h.postDelayed(this, 16) }
    }
    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        web = WebView(this).apply {
            settings.javaScriptEnabled = true
            setBackgroundColor(0)
            webViewClient = WebViewClient()
            loadDataWithBaseURL("http://local", HTML, "text/html", "utf-8", null)
        }
        val p = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START }
        wm.addView(web, p)
        h.post(tick)
    }
    private fun push() {
        val arr = JSONArray()
        for (e in MapFeed.pull()) {
            arr.put(JSONObject().apply {
                put("alive", e.alive); put("team", e.team); put("x", e.x.toDouble()); put("y", e.y.toDouble())
                put("hp", e.hp); put("dist", e.dist.toDouble()); put("angle_deg", e.angle.toDouble()); put("visible", e.visible)
            })
        }
        h.post { web.evaluateJavascript("window.__setEntities($arr)", null) }
    }
    override fun onDestroy() { h.removeCallbacks(tick); if (::web.isInitialized) wm.removeView(web); super.onDestroy() }
    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private val HTML = """
<!doctype html><html><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1,user-scalable=no">
<style>html,body{margin:0;background:transparent;overflow:hidden;font-family:monospace}
#ov{position:fixed;inset:0;pointer-events:none}
#panel{position:fixed;top:64px;left:12px;background:rgba(10,10,10,.88);border:1px solid #262626;
border-radius:10px;color:#e6e6e6;padding:10px 12px;font-size:12px;pointer-events:auto;min-width:150px}
#panel h3{margin:0 0 8px;font-size:12px;letter-spacing:1px;color:#9ecbff}
#panel label{display:flex;align-items:center;gap:8px;cursor:pointer;margin:5px 0}</style></head>
<body><canvas id="ov"></canvas><div id="panel"><h3>MAP MENU</h3>
<label><input type="checkbox" id="radar" checked> Drone Radar</label>
<label><input type="checkbox" id="esp" checked> ESP</label>
<label><input type="checkbox" id="line" checked> Garis Arah</label>
<div id="st" style="font-size:10px;color:#777;margin-top:6px">ready</div></div>
<script>
let list=[];window.__setEntities=(d)=>{list=d;};
const cv=document.getElementById('ov'),ctx=cv.getContext('2d');
const radar=document.getElementById('radar'),esp=document.getElementById('esp'),line=document.getElementById('line'),st=document.getElementById('st');
function fit(){cv.width=innerWidth;cv.height=innerHeight;}addEventListener('resize',fit);fit();
function arrow(cx,cy,deg,dist){
const rad=(deg-90)*Math.PI/180,r=Math.min(cv.width,cv.height)*0.34;
const x=cx+Math.cos(rad)*r,y=cy+Math.sin(rad)*r;
ctx.strokeStyle='#ff2a2a';ctx.lineWidth=2;ctx.setLineDash([5,4]);
ctx.beginPath();ctx.moveTo(cx,cy);ctx.lineTo(x,y);ctx.stroke();ctx.setLineDash([]);
ctx.fillStyle='#ff2a2a';ctx.beginPath();ctx.arc(x,y,5,0,Math.PI*2);ctx.fill();
ctx.fillStyle='#fff';ctx.font='bold 10px monospace';ctx.fillText(Math.round(dist)+'m',x+8,y-8);}
(function loop(){requestAnimationFrame(loop);ctx.clearRect(0,0,cv.width,cv.height);
const cx=cv.width/2,cy=cv.height/2;
if(radar.checked){ctx.strokeStyle='rgba(158,203,255,.18)';ctx.lineWidth=1;
ctx.beginPath();ctx.arc(cx,cy,Math.min(cv.width,cv.height)*0.34,0,Math.PI*2);ctx.stroke();}
st.textContent='enemies: '+list.length;
for(const e of list){if(!e.alive||e.team!==1)continue;
if(radar.checked&&!e.visible)arrow(cx,cy,e.angle_deg||0,e.dist||0);
if(line.checked&&e.visible){ctx.strokeStyle='rgba(255,42,42,.25)';ctx.lineWidth=1;
ctx.beginPath();ctx.moveTo(cx,cy);ctx.lineTo(e.x,e.y);ctx.stroke();}
if(esp.checked&&e.visible){ctx.strokeStyle='#ff2a2a';ctx.lineWidth=1.5;
ctx.strokeRect(e.x-13,e.y-44,26,44);ctx.fillStyle='#fff';ctx.font='bold 10px monospace';
ctx.fillText(Math.round(e.dist)+'m',e.x-12,e.y-48);}}})();
</script></body></html>
""".trimIndent()
    }
}
