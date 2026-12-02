package com.techgenius.tvoslauncher;

import android.app.AlertDialog;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import java.util.List;

public final class AllAppsActivity extends BaseActivity {
    private List<Model.App> apps;private LinearLayout body;
    @Override public void onCreate(Bundle state){super.onCreate(state);body=Ui.page(this,t("Все приложения","All apps"));Ui.add(body,Ui.text(this,t("Удерживайте OK, чтобы добавить или убрать приложение из дока","Hold OK to add or remove a dock app"),16));Ui.work(()->{List<Model.App> found=Model.apps(this);Ui.MAIN.post(()->{if(!isDestroyed()){apps=found;render();}});});}
    private void render(){while(body.getChildCount()>1)body.removeViewAt(1);LinearLayout row=null;int columns=Math.max(2,Math.min(6,(getResources().getDisplayMetrics().widthPixels/Ui.dp(this,1)-48)/140));int n=0;List<String> dock=Model.dock(this,apps);
        for(Model.App app:apps){if(n++%columns==0){row=Ui.row(this);Ui.add(body,row);}LinearLayout card=Ui.column(this);Ui.pad(card,10);card.setGravity(Gravity.CENTER);Ui.focusable(card);card.setSelected(dock.contains(app.pkg));ImageView icon=new ImageView(this);icon.setImageDrawable(app.icon);card.addView(icon,new LinearLayout.LayoutParams(Ui.dp(this,56),Ui.dp(this,56)));android.widget.TextView label=Ui.text(this,app.label,15);label.setMaxLines(2);card.addView(label);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(Ui.dp(this,132),Ui.dp(this,118));p.setMargins(4,4,4,4);row.addView(card,p);
            card.setOnClickListener(v->{if(getIntent().getBooleanExtra("edit_dock",false)){Model.toggleDock(this,app.pkg,apps);card.setSelected(Model.dock(this,apps).contains(app.pkg));}else Model.launch(this,app.pkg);});
            card.setOnLongClickListener(v->{Model.toggleDock(this,app.pkg,apps);card.setSelected(Model.dock(this,apps).contains(app.pkg));return true;});
        }if(body.getChildCount()>1)((LinearLayout)body.getChildAt(1)).getChildAt(0).requestFocus();
    }
}
