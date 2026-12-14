package com.spdir.vpn;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Intent;
import android.net.VpnService;
import android.os.Build;
import android.os.ParcelFileDescriptor;
import android.util.Log;
import go.Seq;
import libv2ray.CoreCallbackHandler;
import libv2ray.CoreController;
import libv2ray.Libv2ray;
import libv2ray.ProcessFinder;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;

public class SpdirVpnService extends VpnService {
    public static final String ACTION_STATUS="com.spdir.vpn.STATUS";
    public static final String EXTRA_STATUS="status";
    public static final String ACTION_DISCONNECT="com.spdir.vpn.DISCONNECT";
    private static final String TAG="SPDIR", CHANNEL_ID="spdir_vpn";
    private static final int NOTIFICATION_ID=7;
    private ParcelFileDescriptor tun;
    private CoreController core;
    private boolean stopping;
    @Override public int onStartCommand(Intent intent,int flags,int startId) {
        if(intent!=null && ACTION_DISCONNECT.equals(intent.getAction())) { stopTunnel(); stopSelf(startId); return START_NOT_STICKY; }
        if(core!=null && core.getIsRunning()) { updateNotification("Tunnel started — server not verified"); broadcastStatus("Tunnel started — server not verified"); return START_NOT_STICKY; }
        createNotificationChannel(); startForeground(NOTIFICATION_ID,buildNotification("Starting secure tunnel")); broadcastStatus("Starting connection");
        try { startCore(); updateNotification("Tunnel started — server not verified"); broadcastStatus("Tunnel started — server not verified"); }
        catch(Exception e) {
            Log.e(TAG,"Unable to start Xray tunnel",e); updateNotification("Connection failed — check server profile");
            String failure="Connection failed: "+safeMessage(e); stopTunnel(); broadcastStatus(failure); stopSelf(startId);
        }
        return START_NOT_STICKY;
    }
    private String safeMessage(Exception e) { String m=e.getMessage(); return (m==null||m.trim().isEmpty())?e.getClass().getSimpleName():m; }
    private void startCore() throws Exception {
        Seq.setContext(getApplicationContext());
        File workDir=new File(getFilesDir(),"xray"); if(!workDir.exists()&&!workDir.mkdirs()) throw new IOException("Cannot create Xray working directory");
        Libv2ray.initCoreEnv(workDir.getAbsolutePath(),"SPDIR-VPN");
        String config=readAsset("v2ray_config.json");
        tun=new Builder().setSession("SPDIR VPN").addAddress("10.23.0.2",32).addDnsServer("1.1.1.1").addRoute("0.0.0.0",0).establish();
        if(tun==null) throw new IllegalStateException("Android refused to create VPN interface");
        core=Libv2ray.newCoreController(new CoreCallbackHandler() {
            @Override public long startup(){return 0;}
            @Override public long shutdown(){return 0;}
            @Override public long onEmitStatus(long level,String message){Log.i(TAG,"Xray["+level+"]: "+message);return 0;}
        });
        core.registerProcessFinder(new ProcessFinder() {
            @Override public long findProcessByConnection(String network,String srcIP,long srcPort,String destIP,long destPort){return -1L;}
        });
        core.startLoop(config,tun.getFd()); if(!core.getIsRunning()) throw new IllegalStateException("Xray core did not enter running state");
    }
    private String readAsset(String name) throws IOException {
        try(InputStream in=getAssets().open(name); ByteArrayOutputStream out=new ByteArrayOutputStream()) {
            byte[] buffer=new byte[8192]; int count; while((count=in.read(buffer))!=-1) out.write(buffer,0,count); return out.toString("UTF-8");
        }
    }
    private void createNotificationChannel() {
        if(Build.VERSION.SDK_INT>=26) { NotificationChannel channel=new NotificationChannel(CHANNEL_ID,"SPDIR VPN",NotificationManager.IMPORTANCE_LOW); NotificationManager manager=getSystemService(NotificationManager.class); if(manager!=null) manager.createNotificationChannel(channel); }
    }
    private Notification buildNotification(String message) {
        Intent open=new Intent(this,MainActivity.class); PendingIntent content=PendingIntent.getActivity(this,1,open,pendingFlags());
        Intent stop=new Intent(this,SpdirVpnService.class).setAction(ACTION_DISCONNECT); PendingIntent disconnect=PendingIntent.getService(this,2,stop,pendingFlags());
        Notification.Builder b=Build.VERSION.SDK_INT>=26?new Notification.Builder(this,CHANNEL_ID):new Notification.Builder(this);
        return b.setContentTitle("SPDIR VPN").setContentText(message).setSmallIcon(android.R.drawable.stat_sys_warning).setContentIntent(content).setOngoing(true).addAction(android.R.drawable.ic_menu_close_clear_cancel,"Disconnect",disconnect).build();
    }
    private int pendingFlags(){return PendingIntent.FLAG_UPDATE_CURRENT|(Build.VERSION.SDK_INT>=23?PendingIntent.FLAG_IMMUTABLE:0);}
    private void updateNotification(String message){NotificationManager manager=(NotificationManager)getSystemService(NOTIFICATION_SERVICE);if(manager!=null)manager.notify(NOTIFICATION_ID,buildNotification(message));}
    private void broadcastStatus(String value){Intent i=new Intent(ACTION_STATUS).setPackage(getPackageName()).putExtra(EXTRA_STATUS,value);sendBroadcast(i);}
    private void stopTunnel() {
        if(stopping)return; stopping=true;
        try{if(core!=null&&core.getIsRunning())core.stopLoop();}catch(Exception e){Log.w(TAG,"Error stopping Xray",e);}
        core=null; try{if(tun!=null)tun.close();}catch(IOException e){Log.w(TAG,"Error closing TUN",e);}
        tun=null;stopForeground(true);broadcastStatus("Disconnected");
    }
    @Override public void onDestroy(){stopTunnel();super.onDestroy();}
}
