package com.spdir.vpn;

import android.app.Activity;
import android.content.Intent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.IntentFilter;
import android.net.VpnService;
import android.os.Build;
import android.os.Bundle;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

public class MainActivity extends Activity {
    private static final int VPN_PERMISSION_REQUEST = 71;
    private TextView status;
    private boolean receiverRegistered;
    private final BroadcastReceiver statusReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            if (SpdirVpnService.ACTION_STATUS.equals(intent.getAction())) {
                String value = intent.getStringExtra(SpdirVpnService.EXTRA_STATUS);
                if (value != null) setStatus(value, value.equals("Connected") ? Color.rgb(90,220,150) : Color.rgb(255,205,95));
            }
        }
    };
    private int dp(float value) { return (int)(value * getResources().getDisplayMetrics().density + 0.5f); }
    private TextView text(String value, float size, int color, boolean bold) {
        TextView t = new TextView(this); t.setText(value); t.setTextSize(size); t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD); return t;
    }
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(Color.rgb(8,15,35));
        getWindow().setNavigationBarColor(Color.rgb(8,15,35));
        ScrollView scroll = new ScrollView(this); scroll.setFillViewport(true);
        LinearLayout root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL); root.setPadding(dp(26),dp(44),dp(26),dp(28));
        root.setBackgroundColor(Color.rgb(8,15,35));
        TextView brand = text("SPDIR",34,Color.WHITE,true); brand.setGravity(Gravity.CENTER);
        root.addView(brand,new LinearLayout.LayoutParams(-1,-2));
        TextView sub = text("VPN CLIENT  •  EXPERIMENTAL",12,Color.rgb(130,164,220),true); sub.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(-1,-2); subLp.topMargin=dp(8); root.addView(sub,subLp);
        TextView orb = text("●",58,Color.rgb(60,150,245),true); orb.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams orbLp = new LinearLayout.LayoutParams(-1,-2); orbLp.topMargin=dp(38); root.addView(orb,orbLp);
        status = text("Not connected",20,Color.WHITE,true); status.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams statusLp = new LinearLayout.LayoutParams(-1,-2); statusLp.topMargin=dp(16); root.addView(status,statusLp);
        TextView note = text("Starts the local VPN tunnel. A working server profile is required for internet access.",14,Color.rgb(165,181,208),false);
        note.setGravity(Gravity.CENTER); note.setPadding(0,dp(10),0,dp(24)); root.addView(note,new LinearLayout.LayoutParams(-1,-2));
        Button connect = new Button(this); connect.setText("CONNECT"); connect.setTextSize(16); connect.setAllCaps(false);
        connect.setOnClickListener(v -> requestVpnPermission()); root.addView(connect,new LinearLayout.LayoutParams(-1,dp(54)));
        Button disconnect = new Button(this); disconnect.setText("DISCONNECT"); disconnect.setTextSize(16); disconnect.setAllCaps(false);
        disconnect.setOnClickListener(v -> { Intent stop=new Intent(this,SpdirVpnService.class).setAction(SpdirVpnService.ACTION_DISCONNECT); startService(stop); setStatus("Disconnecting…",Color.rgb(255,205,95)); });
        LinearLayout.LayoutParams disconnectLp=new LinearLayout.LayoutParams(-1,dp(54)); disconnectLp.topMargin=dp(12); root.addView(disconnect,disconnectLp);
        TextView footer=text("SPDIR VPN • Use only with an authorized VPN server.\nServer reachability and real VPN traffic are not verified in this build.",11,Color.rgb(112,132,166),false);
        footer.setGravity(Gravity.CENTER); footer.setPadding(0,dp(36),0,0); root.addView(footer,new LinearLayout.LayoutParams(-1,-2));
        scroll.addView(root); setContentView(scroll);
    }
    private void setStatus(String value,int color) { status.setText(value); status.setTextColor(color); }
    private void requestVpnPermission() { Intent p=VpnService.prepare(this); if(p!=null) startActivityForResult(p,VPN_PERMISSION_REQUEST); else startTunnel(); }
    private void startTunnel() {
        Intent service=new Intent(this,SpdirVpnService.class);
        if(Build.VERSION.SDK_INT>=26) startForegroundService(service); else startService(service);
        setStatus("Starting…",Color.rgb(255,205,95));
    }
    @Override protected void onResume() {
        super.onResume(); IntentFilter filter=new IntentFilter(SpdirVpnService.ACTION_STATUS);
        if(Build.VERSION.SDK_INT>=33) registerReceiver(statusReceiver,filter,Context.RECEIVER_NOT_EXPORTED); else registerReceiver(statusReceiver,filter);
        receiverRegistered=true;
    }
    @Override protected void onPause() {
        if(receiverRegistered) { try { unregisterReceiver(statusReceiver); } catch(IllegalArgumentException ignored) {} receiverRegistered=false; }
        super.onPause();
    }
    @Override protected void onActivityResult(int requestCode,int resultCode,Intent data) {
        super.onActivityResult(requestCode,resultCode,data);
        if(requestCode==VPN_PERMISSION_REQUEST) { if(resultCode==RESULT_OK) startTunnel(); else setStatus("VPN permission denied",Color.rgb(255,120,120)); }
    }
}
