package id.jeda.kebun;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.provider.Settings;
import android.telecom.TelecomManager;
import java.util.*;

final class PhoneApps {
    static List<ResolveInfo> launchable(Context c){
        Intent main=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> items=new ArrayList<>(c.getPackageManager().queryIntentActivities(main,0));
        items.sort(new ResolveInfo.DisplayNameComparator(c.getPackageManager()));
        return items;
    }
    static Set<String> protectedPackages(Context c){
        Set<String> result=new HashSet<>(Arrays.asList(c.getPackageName(),"android","com.android.systemui","com.android.settings","com.android.phone",
                "com.android.emergency","com.android.server.telecom","com.google.android.dialer","com.samsung.android.dialer","com.samsung.android.incallui"));
        PackageManager pm=c.getPackageManager();
        for(Intent intent:new Intent[]{new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
                new Intent(Intent.ACTION_DIAL,Uri.parse("tel:")),new Intent(Settings.ACTION_SETTINGS)}){
            for(ResolveInfo info:pm.queryIntentActivities(intent,0))result.add(info.activityInfo.packageName);
        }
        TelecomManager telecom=c.getSystemService(TelecomManager.class);
        if(telecom!=null){result.add(telecom.getDefaultDialerPackage());result.add(telecom.getSystemDialerPackage());}
        return result;
    }
}
