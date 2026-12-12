package id.jeda.kebun;

import android.app.Activity;
import android.content.Context;
import android.view.View;

final class CompanionPalette {
    static final String[] NAMES = {"Kebun","Aira","Mira","Ranu","Sena","Luma","Orion"};
    static final int[][] COLORS = {
        {0xfff7f6eb, 0xff233d2c, 0xff356040, 0xff595351, 0xffdfeacf, 0xffffffff, 0xffdfeacf},
        {0xfffff6f4, 0xff412832, 0xff71334f, 0xff595351, 0xfff1d4dc, 0xfffffcfb, 0xfff1d4dc},
        {0xfffaf4ea, 0xff453629, 0xff79462d, 0xff595351, 0xffeadcc3, 0xfffffbf5, 0xffeadcc3},
        {0xff202e39, 0xfff7f6f0, 0xffe5d7bd, 0xffcbd5d6, 0xff354a58, 0xff293a47, 0xff354a58},
        {0xfff9f3f5, 0xff452c37, 0xff752f4a, 0xff595351, 0xffe7cfd9, 0xfffffbfd, 0xffe7cfd9},
        {0xff0c2934, 0xfff7f6f0, 0xff75f0d1, 0xffcbd5d6, 0xff1b4852, 0xff153a46, 0xff1b4852},
        {0xff191f33, 0xfff7f6f0, 0xfff0bd68, 0xffcbd5d6, 0xff32384b, 0xff242d42, 0xff32384b}
    };
    static final int[] STYLES = {R.style.JedaKebun, R.style.JedaAira, R.style.JedaMira, R.style.JedaRanu, R.style.JedaSena, R.style.JedaLuma, R.style.JedaOrion};
    static int index(String name){return Math.max(0, java.util.Arrays.asList(NAMES).indexOf(name));}
    static String active(Context context){
        if (!BuildConfig.DEBUG && !EntitlementClient.active(context)) return "Kebun";
        return new GardenState(context).p.getString("theme","Kebun");
    }
    static int[] apply(Activity activity,String name){
        int index=index(name);
        activity.setTheme(STYLES[index]);
        int[] colors=COLORS[index];
        boolean light=android.graphics.Color.luminance(colors[0])>0.5;
        activity.getWindow().getDecorView().setSystemUiVisibility(light ? View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR : 0);
        activity.getWindow().setStatusBarColor(colors[0]);
        activity.getWindow().setNavigationBarColor(colors[5]);
        return colors;
    }
}
