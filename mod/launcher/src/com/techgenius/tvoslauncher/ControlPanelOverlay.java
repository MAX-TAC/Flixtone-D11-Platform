package com.techgenius.tvoslauncher;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;

/** Minimal flat control panel. No framebuffer snapshots, blur or memory cleaner. */
final class ControlPanelOverlay {
    static void show(Activity a){String[] labels={I18n.t(a,"Настройки проектора","Projector settings"),"HDMI 1","HDMI 2",I18n.t(a,"Недавние приложения","Recent apps"),I18n.t(a,"Все приложения","All apps")};new AlertDialog.Builder(a).setTitle(I18n.t(a,"Управление","Controls")).setItems(labels,(d,n)->{switch(n){case 0:Ui.start(a,new Intent("android.settings.SETTINGS"));break;case 1:case 2:Inputs.open(a,n);break;case 3:RecentAppsOverlay.show(a);break;case 4:Ui.start(a,new Intent(a,AllAppsActivity.class));break;}}).show();}
}
