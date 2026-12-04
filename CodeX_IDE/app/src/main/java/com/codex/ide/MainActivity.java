package com.codex.ide;

import android.app.*;
import android.os.*;
import android.content.*;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.zip.*;
import org.json.JSONObject;
import java.net.URL;
import java.net.HttpURLConnection;
import java.io.OutputStream;
import android.os.Handler;
import android.os.Looper;

public class MainActivity extends Activity {
    final int BG=Color.rgb(12,16,25), PANEL=Color.rgb(22,28,41), ACCENT=Color.rgb(117,86,255);
    LinearLayout root, body, top;
    File workspace, currentProject, currentFile;
    EditText editor;
    TextView fileLabel, status;
    String activeTab="projects";
    // إعدادات GitHub OAuth موجودة هنا داخل MainActivity.java.
    // Device Flow لا يستخدم Client Secret؛ لا تضع أي Secret داخل APK.
    // استبدل Client ID أدناه بمعرّف OAuth App الخاص بك عند الحاجة.
    final String GITHUB_CLIENT_ID="Ov23liGPo8PmbUT32PXE";
    final String GITHUB_DEVICE_URL="https://github.com/login/device";
    Handler ghHandler=new Handler(Looper.getMainLooper());
    String ghDeviceCode="";
    int ghInterval=5;
    long ghExpiresAt=0;
    AlertDialog ghDialog;
    volatile boolean ghRequestInFlight=false;
    long ghNextPollAt=0;
    Runnable ghPollRunnable;
    final String[] languages={"Java","HTML","CSS","JavaScript","Kotlin","Dart","Python"};
    @Override public void onCreate(Bundle b){super.onCreate(b);
        workspace=new File(getExternalFilesDir(null),"projects"); workspace.mkdirs();
        String savedToken=getSharedPreferences("github_auth",MODE_PRIVATE).getString("token","");
        if(savedToken.isEmpty()) showLogin(); else showShell();
    }
    @Override protected void onResume(){super.onResume();
        // Device Flow is completed by polling; it does not depend on a browser redirect.
        if(!ghDeviceCode.isEmpty()) scheduleGitHubPoll(Math.max(0,ghNextPollAt-System.currentTimeMillis()));
    }
    @Override protected void onDestroy(){
        if(ghPollRunnable!=null)ghHandler.removeCallbacks(ghPollRunnable);
        super.onDestroy();
    }
    int dp(float v){return (int)(v*getResources().getDisplayMetrics().density);}
    TextView text(String s,int size,int color){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);return t;}
    GradientDrawable bg(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
    LinearLayout column(){LinearLayout l=new LinearLayout(this);l.setOrientation(1);return l;}
    LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setOrientation(0);l.setGravity(Gravity.CENTER_VERTICAL);return l;}

    void showLogin(){
        root=column();root.setBackgroundColor(BG);setContentView(root);
        LinearLayout header=row();header.setGravity(Gravity.CENTER_VERTICAL);header.setPadding(dp(22),dp(22),dp(22),dp(22));
        TextView menu=text("⋮",27,0xffdce5f7);header.addView(menu);
        TextView brand=text("codex SAS",22,Color.WHITE);brand.setTypeface(null,Typeface.BOLD);brand.setGravity(Gravity.RIGHT|Gravity.CENTER_VERTICAL);
        header.addView(brand,new LinearLayout.LayoutParams(0,-2,1));root.addView(header);
        View line=new View(this);line.setBackgroundColor(0xff222c40);root.addView(line,new LinearLayout.LayoutParams(-1,dp(1)));
        ScrollView scroll=new ScrollView(this);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout holder=column();holder.setGravity(Gravity.CENTER_HORIZONTAL);holder.setPadding(dp(22),dp(42),dp(22),dp(35));scroll.addView(holder);
        LinearLayout card=column();card.setGravity(Gravity.CENTER_HORIZONTAL);card.setPadding(dp(22),dp(30),dp(22),dp(28));card.setBackground(bg(PANEL,24));
        GradientDrawable stroke=bg(PANEL,24);stroke.setStroke(dp(1),0xff34435f);card.setBackground(stroke);
        LinearLayout.LayoutParams cardP=new LinearLayout.LayoutParams(-1,-2);holder.addView(card,cardP);
        TextView logo=text("🤖",88,Color.WHITE);logo.setGravity(Gravity.CENTER);card.addView(logo);
        TextView gear=text("⚙",38,0xff27c9ff);gear.setGravity(Gravity.CENTER);gear.setPadding(0,dp(2),0,dp(8));card.addView(gear);
        TextView name=text("codex SAS",29,Color.WHITE);name.setTypeface(null,Typeface.BOLD);name.setGravity(Gravity.CENTER);card.addView(name);
        TextView desc=text("سجّل الدخول بحسابك في GitHub لإدارة مشاريعك\\nومتابعة العمل مباشرة من هاتفك.",15,0xff9ca8bb);
        desc.setGravity(Gravity.CENTER);desc.setLineSpacing(dp(5),1f);desc.setPadding(0,dp(22),0,dp(28));card.addView(desc);
        TextView login=button("تسجيل الدخول بحساب GitHub   ↗");login.setTextSize(17);login.setTextColor(0xff071426);
        GradientDrawable lg=new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,new int[]{0xff76aaff,0xff4385f5});lg.setCornerRadius(dp(16));login.setBackground(lg);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(62));card.addView(login,lp);
        login.setOnClickListener(v->startGitHubLogin());
        TextView foot=text("بيئة تطوير وبرمجة متكاملة على هاتفك",12,0xff65748c);foot.setGravity(Gravity.CENTER);foot.setPadding(0,dp(22),0,0);holder.addView(foot);
    }
    void showShell(){
        root=column();root.setBackgroundColor(BG);setContentView(root);
        LinearLayout header=column();header.setPadding(dp(18),dp(18),dp(18),dp(12));header.setBackgroundColor(PANEL);
        LinearLayout h=row(); TextView logo=text("⌘",30,Color.WHITE);logo.setTypeface(null,Typeface.BOLD);h.addView(logo);
        LinearLayout titles=column();titles.setPadding(dp(10),0,0,0);titles.addView(text("codex SAS",22,Color.WHITE));titles.addView(text("بيئة تطوير وبرمجة للموبايل",11,0xffaab3c5));h.addView(titles,new LinearLayout.LayoutParams(0,-2,1));
        TextView ver=text("v1.0",11,0xffc8c0ff);h.addView(ver);header.addView(h);root.addView(header);
        body=column();body.setPadding(dp(14),dp(14),dp(14),dp(12));root.addView(body,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout nav=row();nav.setPadding(dp(8),dp(8),dp(8),dp(8));nav.setBackgroundColor(PANEL);
        String[][] tabs={{"▦","Projects"},{"</>","Editor"},{"⚙","Build"}};
        for(String[] tab:tabs){TextView b=button(tab[0]+"\n"+tab[1]);b.setGravity(Gravity.CENTER);b.setTextSize(12);b.setBackground(activeTab.equals(tab[1].toLowerCase())?bg(0xff39305f,12):bg(PANEL,12));
            b.setOnClickListener(v->{activeTab=tab[1].toLowerCase();render();});LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(54),1);p.setMargins(dp(3),0,dp(3),0);nav.addView(b,p);}
        root.addView(nav);
        render();
    }
    TextView button(String s){TextView t=text(s,14,Color.WHITE);t.setGravity(Gravity.CENTER);t.setPadding(dp(12),dp(12),dp(12),dp(12));t.setBackground(bg(ACCENT,12));return t;}
    void addButton(LinearLayout parent,String label,Runnable action){TextView b=button(label);parent.addView(b);b.setOnClickListener(v->action.run());}
    void render(){body.removeAllViews();if(activeTab.equals("projects"))showProjects();else if(activeTab.equals("editor"))showEditor();else showBuild();}
    void showProjects(){
        TextView heading=text("مشاريعي",24,Color.WHITE);body.addView(heading);body.addView(text("أنشئ مشاريعك واحفظ ملفاتك على الجهاز",13,0xffaab3c5));
        String ghUser=getSharedPreferences("github_auth",MODE_PRIVATE).getString("username","");
        String ghLabel=ghUser.isEmpty()?"تسجيل الدخول عبر GitHub":"GitHub متصل: @"+ghUser;
        TextView ghButton=button("●  "+ghLabel);
        LinearLayout.LayoutParams ghp=new LinearLayout.LayoutParams(-1,-2);ghp.topMargin=dp(12);body.addView(ghButton,ghp);
        ghButton.setOnClickListener(v->{if(ghUser.isEmpty())startGitHubLogin();else githubAccountDialog(ghUser);});
        LinearLayout actions=row();actions.setPadding(0,dp(16),0,dp(12));TextView create=button("+ مشروع جديد");actions.addView(create,new LinearLayout.LayoutParams(0,-2,1));create.setOnClickListener(v->newProjectDialog());
        TextView importBtn=button("استيراد ZIP");LinearLayout.LayoutParams ip=new LinearLayout.LayoutParams(0,-2,1);ip.setMargins(dp(8),0,0,0);actions.addView(importBtn,ip);importBtn.setOnClickListener(v->pickZip());body.addView(actions);
        File[] dirs=workspace.listFiles(File::isDirectory);
        if(dirs==null||dirs.length==0){empty("لا توجد مشاريع بعد","اضغط مشروع جديد للبدء");return;}
        Arrays.sort(dirs,(a,b)->Long.compare(b.lastModified(),a.lastModified()));
        for(File f:dirs){LinearLayout card=column();card.setPadding(dp(14),dp(12),dp(14),dp(12));card.setBackground(bg(PANEL,14));LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-1,-2);cp.bottomMargin=dp(9);body.addView(card,cp);
            card.addView(text("📁  "+f.getName(),16,Color.WHITE));card.addView(text("آخر تعديل: "+new Date(f.lastModified()).toString(),11,0xff9ba7bb));
            LinearLayout r=row();TextView open=button("فتح المشروع");r.addView(open,new LinearLayout.LayoutParams(0,-2,1));open.setOnClickListener(v->{currentProject=f;currentFile=findFirst(f);activeTab="editor";render();});
            TextView export=button("تصدير ZIP");LinearLayout.LayoutParams ep=new LinearLayout.LayoutParams(0,-2,1);ep.setMargins(dp(8),0,0,0);r.addView(export,ep);export.setOnClickListener(v->exportZip(f));card.addView(r);
        }
    }
    void empty(String a,String b){LinearLayout box=column();box.setGravity(Gravity.CENTER);box.setPadding(dp(20),dp(45),dp(20),dp(20));box.addView(text("◇",42,0xff8170ff));box.addView(text(a,17,Color.WHITE));box.addView(text(b,12,0xff9ba7bb));body.addView(box);}
    void newProjectDialog(){EditText name=new EditText(this);name.setSingleLine(true);name.setHint("مثال: MyFirstApp");LinearLayout wrap=column();wrap.setPadding(dp(18),0,dp(18),0);wrap.addView(name);
        Spinner type=new Spinner(this);String[] opts={"Android Java","HTML / CSS / JavaScript","JavaScript","Python"};type.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,opts));wrap.addView(type);
        new AlertDialog.Builder(this).setTitle("إنشاء مشروع").setView(wrap).setPositiveButton("إنشاء",(d,w)->{String n=name.getText().toString().trim().replaceAll("[^A-Za-z0-9_-]","_");if(n.isEmpty())n="NewProject";File f=new File(workspace,n);int i=2;while(f.exists())f=new File(workspace,n+(i++));f.mkdirs();createTemplate(f,type.getSelectedItemPosition());currentProject=f;currentFile=findFirst(f);activeTab="editor";render();}).setNegativeButton("إلغاء",null).show();}
    void createTemplate(File f,int type){
        try{
            if(type==0){
                write(new File(f,"README.md"),"# "+f.getName()+"\nAndroid Java starter project.\n");
                write(new File(f,"settings.gradle"),
                    "pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }\n"+
                    "dependencyResolutionManagement { repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS); repositories { google(); mavenCentral() } }\n"+
                    "rootProject.name = \""+f.getName()+"\"\n"+
                    "include ':app'\n");
                write(new File(f,"build.gradle"),
                    "plugins { id 'com.android.application' version '8.7.3' apply false }\n");
                write(new File(f,"gradle.properties"),
                    "org.gradle.jvmargs=-Xmx2048m -Dfile.encoding=UTF-8\nandroid.useAndroidX=true\n");
                write(new File(f,"app/build.gradle"),
                    "plugins { id 'com.android.application' }\n"+
                    "android {\n"+
                    "    namespace 'com.example.app'\n"+
                    "    compileSdk 35\n"+
                    "    defaultConfig { applicationId 'com.example.app'; minSdk 23; targetSdk 35 }\n"+
                    "}\n");
                write(new File(f,"app/src/main/AndroidManifest.xml"),
                    "<manifest xmlns:android=\"http://schemas.android.com/apk/res/android\">\n"+
                    "    <application android:theme=\"@android:style/Theme.Material.Light.NoActionBar\" android:label=\"My App\">\n"+
                    "        <activity android:name=\".MainActivity\" android:exported=\"true\">\n"+
                    "            <intent-filter>\n"+
                    "                <action android:name=\"android.intent.action.MAIN\" />\n"+
                    "                <category android:name=\"android.intent.category.LAUNCHER\" />\n"+
                    "            </intent-filter>\n"+
                    "        </activity>\n"+
                    "    </application>\n"+
                    "</manifest>\n");
                write(new File(f,"app/src/main/java/com/example/app/MainActivity.java"),
                    "package com.example.app;\n"+
                    "import android.app.Activity;\n"+
                    "import android.os.Bundle;\n"+
                    "import android.widget.TextView;\n"+
                    "public class MainActivity extends Activity {\n"+
                    "    @Override public void onCreate(Bundle b) {\n"+
                    "        super.onCreate(b);\n"+
                    "        TextView t = new TextView(this);\n"+
                    "        t.setText(\"Hello from codex SAS\");\n"+
                    "        setContentView(t);\n"+
                    "    }\n"+
                    "}\n");
            }else if(type==1){
                write(new File(f,"index.html"),
                    "<!doctype html>\n"+
                    "<html lang=\"ar\" dir=\"rtl\">\n"+
                    "<head>\n"+
                    "  <meta charset=\"utf-8\">\n"+
                    "  <meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">\n"+
                    "  <title>"+f.getName()+"</title>\n"+
                    "  <link rel=\"stylesheet\" href=\"style.css\">\n"+
                    "</head>\n"+
                    "<body>\n"+
                    "  <main><h1>مرحباً بك</h1><p>ابدأ بناء موقعك هنا.</p><button id=\"hello\">اضغط هنا</button></main>\n"+
                    "  <script src=\"script.js\"></script>\n"+
                    "</body>\n"+
                    "</html>\n");
                write(new File(f,"style.css"),
                    "body{font-family:Arial;background:#101827;color:white;display:grid;place-items:center;min-height:100vh}\n"+
                    "main{text-align:center}\n"+
                    "button{padding:12px 20px;border:0;border-radius:10px;background:#7556ff;color:white}\n");
                write(new File(f,"script.js"),
                    "document.getElementById('hello').addEventListener('click',()=>alert('Hello from codex SAS!'));\n");
            }else if(type==2){
                write(new File(f,"index.js"),"// JavaScript project\nconsole.log('Hello from codex SAS');\n");
            }else{
                write(new File(f,"main.py"),"print('Hello from codex SAS')\n");
            }
        }catch(Exception e){
            toast("تعذر إنشاء القالب: "+e.getMessage());
        }
    }
    File findFirst(File dir){File[] fs=dir.listFiles();if(fs!=null){Arrays.sort(fs);for(File f:fs){if(f.isFile())return f;File x=findFirst(f);if(x!=null)return x;}}return null;}
    void showEditor(){
        if(currentProject==null){File[] ds=workspace.listFiles(File::isDirectory);if(ds!=null&&ds.length>0)currentProject=ds[0];}
        if(currentProject==null){empty("افتح مشروعاً أولاً","أنشئ مشروعاً من تبويب المشاريع");return;}
        LinearLayout bar=row();TextView title=text(currentProject.getName(),17,Color.WHITE);bar.addView(title,new LinearLayout.LayoutParams(0,-2,1));TextView filesBtn=button("الملفات");bar.addView(filesBtn);filesBtn.setOnClickListener(v->fileDialog());body.addView(bar);
        fileLabel=text(currentFile==null?"لم يتم اختيار ملف":currentFile.getName(),12,0xffb8b2ff);fileLabel.setPadding(0,dp(8),0,dp(8));body.addView(fileLabel);
        editor=new EditText(this);editor.setGravity(Gravity.TOP|Gravity.START);editor.setTextColor(0xffe6eaf2);editor.setHintTextColor(0xff7e899d);editor.setHint("اكتب الكود هنا...");editor.setTextSize(13);editor.setTypeface(Typeface.MONOSPACE);editor.setPadding(dp(12),dp(12),dp(12),dp(12));editor.setBackground(bg(0xff090d15,10));editor.setSingleLine(false);editor.setHorizontallyScrolling(true);body.addView(editor,new LinearLayout.LayoutParams(-1,0,1));
        if(currentFile!=null){try{editor.setText(read(currentFile));}catch(Exception e){toast("تعذر فتح الملف");}}
        LinearLayout actions=row();actions.setPadding(0,dp(10),0,0);TextView save=button("حفظ الملف");actions.addView(save,new LinearLayout.LayoutParams(0,-2,1));save.setOnClickListener(v->saveCurrent());
        TextView newFile=button("+ ملف");LinearLayout.LayoutParams np=new LinearLayout.LayoutParams(0,-2,1);np.setMargins(dp(8),0,0,0);actions.addView(newFile,np);newFile.setOnClickListener(v->newFileDialog());body.addView(actions);
        TextView hint=text("ملاحظة: المحرر يحفظ النصوص؛ تلوين الصياغة والإكمال الذكي قيد التطوير.",10,0xff8792a6);hint.setPadding(0,dp(8),0,0);body.addView(hint);
    }
    void fileDialog(){ArrayList<File> list=new ArrayList<>();collect(currentProject,list);String[] names=new String[list.size()];for(int i=0;i<list.size();i++)names[i]=list.get(i).getAbsolutePath().substring(currentProject.getAbsolutePath().length()+1);new AlertDialog.Builder(this).setTitle("ملفات المشروع").setItems(names,(d,w)->{currentFile=list.get(w);render();}).setPositiveButton("إغلاق",null).show();}
    void collect(File d,List<File> out){File[] fs=d.listFiles();if(fs!=null){Arrays.sort(fs);for(File f:fs){if(f.isDirectory())collect(f,out);else out.add(f);}}}
    void newFileDialog(){EditText e=new EditText(this);e.setHint("filename.java");new AlertDialog.Builder(this).setTitle("ملف جديد").setView(e).setPositiveButton("إنشاء",(d,w)->{String n=e.getText().toString().trim();if(n.isEmpty())return;File f=new File(currentProject,n);try{if(f.getParentFile()!=null)f.getParentFile().mkdirs();write(f,"");currentFile=f;render();}catch(Exception ex){toast("تعذر إنشاء الملف");}}).setNegativeButton("إلغاء",null).show();}
    void saveCurrent(){if(currentFile==null){toast("اختر ملفاً أولاً");return;}try{write(currentFile,editor.getText().toString());toast("تم حفظ الملف ✓");}catch(Exception e){toast("فشل الحفظ");}}

    void startGitHubLogin(){
        toast("جارٍ تجهيز تسجيل الدخول عبر GitHub...");
        new Thread(()->{
            try{
                JSONObject j=githubPost("https://github.com/login/device/code",
                    "client_id="+urlEncode(GITHUB_CLIENT_ID)+"&scope="+urlEncode("read:user"));
                String device=j.optString("device_code");
                String user=j.optString("user_code");
                int interval=j.optInt("interval",5);
                int expires=j.optInt("expires_in",900);
                if(device.isEmpty()||user.isEmpty())throw new Exception("لم يستلم التطبيق رمز التحقق من GitHub");
                ghDeviceCode=device;ghInterval=Math.max(5,interval);ghExpiresAt=System.currentTimeMillis()+expires*1000L;
                runOnUiThread(()->showGitHubCode(user));
            }catch(Exception e){runOnUiThread(()->toast("تعذر بدء تسجيل الدخول: "+e.getMessage()));}
        }).start();
    }
    JSONObject githubPost(String endpoint,String body)throws Exception{
        HttpURLConnection c=(HttpURLConnection)new URL(endpoint).openConnection();
        c.setRequestMethod("POST");c.setConnectTimeout(15000);c.setReadTimeout(15000);
        c.setDoOutput(true);c.setRequestProperty("Accept","application/json");
        c.setRequestProperty("Content-Type","application/x-www-form-urlencoded");
        c.setRequestProperty("User-Agent","codex-SAS-Android");
        byte[] data=body.getBytes("UTF-8");
        OutputStream out=c.getOutputStream();out.write(data);out.close();
        InputStream in=(c.getResponseCode()>=200&&c.getResponseCode()<400)?c.getInputStream():c.getErrorStream();
        ByteArrayOutputStream b=new ByteArrayOutputStream();byte[] buf=new byte[4096];int n;
        while((n=in.read(buf))!=-1)b.write(buf,0,n);in.close();
        int status=c.getResponseCode();c.disconnect();
        JSONObject result=new JSONObject(b.toString("UTF-8"));
        if(status<200||status>=300)throw new Exception(result.optString("error_description",result.optString("message","HTTP "+status)));
        return result;
    }
    String urlEncode(String s)throws Exception{return java.net.URLEncoder.encode(s,"UTF-8");}
    void showGitHubCode(String userCode){
        LinearLayout box=column();box.setPadding(dp(18),dp(10),dp(18),dp(4));
        TextView info=text("افتح GitHub وأدخل رمز التحقق التالي لإكمال الربط:",14,Color.WHITE);box.addView(info);
        TextView code=text(userCode,30,0xff8eb4ff);code.setGravity(Gravity.CENTER);code.setTypeface(null,Typeface.BOLD);code.setPadding(0,dp(18),0,dp(18));box.addView(code);
        TextView url=text("https://github.com/login/device",13,0xff9fb5e9);url.setGravity(Gravity.CENTER);box.addView(url);
        TextView note=text("بعد الضغط على Continue في GitHub ارجع إلى codex SAS. لا تنتظر تحويل المتصفح؛ التطبيق يتحقق من الموافقة تلقائياً.",13,0xffaab7cc);
        note.setGravity(Gravity.CENTER);note.setPadding(0,dp(12),0,0);box.addView(note);
        ghDialog=new AlertDialog.Builder(this).setTitle("تسجيل الدخول عبر GitHub").setView(box)
            .setPositiveButton("فتح GitHub",null).setNeutralButton("نسخ الرمز",null)
            .setNegativeButton("إلغاء", (d,w)->{ghDeviceCode="";ghHandler.removeCallbacksAndMessages(null);}).create();
        ghDialog.setOnShowListener(d->{
            ghDialog.getButton(-1).setOnClickListener(v->{
                try{
                    // Chrome Custom Tabs keeps the secure GitHub sign-in in a browser surface.
                    Intent intent=new Intent(Intent.ACTION_VIEW,Uri.parse(GITHUB_DEVICE_URL));
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(intent);
                }catch(Exception e){toast("تعذر فتح GitHub: "+e.getMessage());}
            });
            ghDialog.getButton(-3).setOnClickListener(v->{
                try {
                    android.content.ClipboardManager clipboard=(android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
                    clipboard.setPrimaryClip(ClipData.newPlainText("GitHub verification code",userCode));
                    toast("تم نسخ رمز التحقق");
                } catch(Exception e) {
                    toast("تعذر نسخ الرمز");
                }
            });
        });
        ghDialog.show();
        pollGitHubToken();
    }
    void scheduleGitHubPoll(long delayMs){
        if(ghDeviceCode.isEmpty() || ghRequestInFlight)return;
        if(ghPollRunnable!=null)ghHandler.removeCallbacks(ghPollRunnable);
        long safeDelay=Math.max(0,delayMs);
        ghNextPollAt=System.currentTimeMillis()+safeDelay;
        ghPollRunnable=()->{
            if(ghDeviceCode.isEmpty() || ghRequestInFlight)return;
            ghRequestInFlight=true;
            new Thread(()->{
                try{
                    JSONObject j=githubPost("https://github.com/login/oauth/access_token",
                        "client_id="+urlEncode(GITHUB_CLIENT_ID)+"&device_code="+urlEncode(ghDeviceCode)+"&grant_type=urn:ietf:params:oauth:grant-type:device_code");
                    String token=j.optString("access_token");
                    if(!token.isEmpty()){
                        String username=githubGetUsername(token);
                        getSharedPreferences("github_auth",MODE_PRIVATE).edit().putString("token",token).putString("username",username).apply();
                        ghDeviceCode="";ghRequestInFlight=false;
                        runOnUiThread(()->{if(ghDialog!=null&&ghDialog.isShowing())ghDialog.dismiss();toast("تم ربط GitHub بنجاح ✓");activeTab="projects";showShell();});
                        return;
                    }
                    String error=j.optString("error");
                    if("authorization_pending".equals(error)){
                        ghRequestInFlight=false;scheduleGitHubPoll(ghInterval*1000L);return;
                    }
                    if("slow_down".equals(error)){
                        ghInterval=Math.max(ghInterval+5,j.optInt("interval",ghInterval+5));
                        ghRequestInFlight=false;scheduleGitHubPoll(ghInterval*1000L);return;
                    }
                    if("access_denied".equals(error)||"expired_token".equals(error)||"token_expired".equals(error)){
                        ghDeviceCode="";ghRequestInFlight=false;
                        runOnUiThread(()->{if(ghDialog!=null&&ghDialog.isShowing())ghDialog.dismiss();toast("تم إلغاء الدخول أو انتهت صلاحية الرمز. ابدأ تسجيل الدخول من جديد.");});return;
                    }
                    throw new Exception(j.optString("error_description",error.isEmpty()?j.toString():error));
                }catch(Exception e){
                    ghRequestInFlight=false;
                    // Retry temporary network errors with a longer delay instead of leaving a permanent spinner.
                    if(!ghDeviceCode.isEmpty() && System.currentTimeMillis()<ghExpiresAt){
                        runOnUiThread(()->toast("تعذر الاتصال مؤقتاً، سأعيد المحاولة: "+e.getMessage()));
                        scheduleGitHubPoll(Math.max(ghInterval,10)*1000L);
                    }else{
                        ghDeviceCode="";
                        runOnUiThread(()->{if(ghDialog!=null&&ghDialog.isShowing())ghDialog.dismiss();toast("فشل تسجيل الدخول: "+e.getMessage());});
                    }
                }
            }).start();
        };
        ghHandler.postDelayed(ghPollRunnable,safeDelay);
    }
    void pollGitHubToken(){
        if(ghDeviceCode.isEmpty())return;
        if(System.currentTimeMillis()>ghExpiresAt){ghDeviceCode="";if(ghDialog!=null)ghDialog.dismiss();toast("انتهت صلاحية الرمز. حاول تسجيل الدخول مجدداً.");return;}
        scheduleGitHubPoll(ghInterval*1000L);
    }
    String githubGetUsername(String token)throws Exception{
        HttpURLConnection c=(HttpURLConnection)new URL("https://api.github.com/user").openConnection();
        c.setConnectTimeout(15000);c.setReadTimeout(15000);
        c.setRequestProperty("Authorization","Bearer "+token);c.setRequestProperty("Accept","application/vnd.github+json");
        c.setRequestProperty("User-Agent","codex-SAS-Android");
        InputStream in=c.getInputStream();ByteArrayOutputStream b=new ByteArrayOutputStream();byte[] buf=new byte[4096];int n;
        while((n=in.read(buf))!=-1)b.write(buf,0,n);in.close();c.disconnect();
        return new JSONObject(b.toString("UTF-8")).optString("login","GitHub User");
    }
    void githubAccountDialog(String username){
        new AlertDialog.Builder(this).setTitle("حساب GitHub")
            .setMessage("الحساب المتصل: @"+username+"\\n\\nالربط يتيح تسجيل الدخول. مزامنة المستودعات ورفع الملفات تحتاج إضافتها كميزة منفصلة.")
            .setPositiveButton("فصل الحساب",(d,w)->{
                getSharedPreferences("github_auth",MODE_PRIVATE).edit().clear().apply();
                toast("تم فصل حساب GitHub");showLogin();
            }).setNegativeButton("إغلاق",null).show();
    }
    void showBuild(){
        body.addView(text("بناء التطبيق",24,Color.WHITE));body.addView(text("Build Android APK",13,0xffaab3c5));
        LinearLayout card=column();card.setPadding(dp(16),dp(16),dp(16),dp(16));card.setBackground(bg(PANEL,14));LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-1,-2);cp.topMargin=dp(16);body.addView(card,cp);
        card.addView(text("⚙  نظام البناء",18,Color.WHITE));card.addView(text("يتم تجهيز المشروع وملفات Gradle للتجميع. بناء APK يحتاج بيئة Android SDK وGradle، لذلك أرفقنا إعداد GitHub Actions لتجميع المشروع في السحابة.",13,0xffb0bbcd));
        addButton(card,"تعليمات بناء APK",()->buildHelp());
        LinearLayout c2=column();c2.setPadding(dp(16),dp(16),dp(16),dp(16));c2.setBackground(bg(PANEL,14));LinearLayout.LayoutParams p2=new LinearLayout.LayoutParams(-1,-2);p2.topMargin=dp(12);body.addView(c2,p2);
        c2.addView(text("المشروع الحالي",17,Color.WHITE));c2.addView(text(currentProject==null?"لم يتم اختيار مشروع":currentProject.getAbsolutePath(),11,0xffaab3c5));
        addButton(c2,"تصدير المشروع ZIP",()->{if(currentProject!=null)exportZip(currentProject);else toast("اختر مشروعاً أولاً");});
        addButton(body,"فتح المشاريع",()->{activeTab="projects";render();});
        body.addView(text("تنبيه: هذا الإصدار الأول يوفر إدارة الملفات والمحرر والقوالب والتصدير. لا يدّعي تجميع APK محلياً من داخل الهاتف بعد.",11,0xffffc078));
    }
    void buildHelp(){new AlertDialog.Builder(this).setTitle("كيفية بناء APK").setMessage("1) صدّر مشروع Android بصيغة ZIP.\n2) ارفع ملفات المشروع إلى مستودع GitHub.\n3) افتح تبويب Actions وشغّل Android Build.\n4) نزّل APK من Artifacts بعد نجاح البناء.\n\nيجب أن يحتوي المشروع على Gradle Wrapper أو تثبيت Gradle متوافق.").setPositiveButton("حسناً",null).show();}
    void pickZip(){Intent i=new Intent(Intent.ACTION_GET_CONTENT);i.setType("application/zip");startActivityForResult(i,10);}
    @Override protected void onActivityResult(int r,int c,Intent data){super.onActivityResult(r,c,data);if(r==10&&c==RESULT_OK&&data!=null){try{File dest=new File(workspace,"Imported_"+System.currentTimeMillis());dest.mkdirs();InputStream in=getContentResolver().openInputStream(data.getData());unzip(in,dest);currentProject=dest;currentFile=findFirst(dest);activeTab="editor";render();}catch(Exception e){toast("فشل الاستيراد: "+e.getMessage());}}}
    void unzip(InputStream in,File dest)throws Exception{ZipInputStream z=new ZipInputStream(in);ZipEntry e;byte[] b=new byte[8192];while((e=z.getNextEntry())!=null){File out=new File(dest,e.getName());if(!out.getCanonicalPath().startsWith(dest.getCanonicalPath()+File.separator))continue;if(e.isDirectory())out.mkdirs();else{out.getParentFile().mkdirs();FileOutputStream o=new FileOutputStream(out);int n;while((n=z.read(b))>0)o.write(b,0,n);o.close();}z.closeEntry();}z.close();}
    void exportZip(File dir){try{File zip=new File(getCacheDir(),dir.getName()+".zip");ZipOutputStream z=new ZipOutputStream(new FileOutputStream(zip));zipDir(dir,dir,z);z.close();Intent s=new Intent(Intent.ACTION_SEND);s.setType("application/zip");s.putExtra(Intent.EXTRA_STREAM,Uri.fromFile(zip));s.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);startActivity(Intent.createChooser(s,"تصدير المشروع"));}catch(Exception e){toast("فشل التصدير: "+e.getMessage());}}
    void zipDir(File rootDir,File f,ZipOutputStream z)throws Exception{File[] fs=f.listFiles();if(fs==null)return;byte[] b=new byte[8192];for(File x:fs){if(x.isDirectory())zipDir(rootDir,x,z);else{String name=rootDir.toURI().relativize(x.toURI()).getPath();z.putNextEntry(new ZipEntry(name));FileInputStream in=new FileInputStream(x);int n;while((n=in.read(b))>0)z.write(b,0,n);in.close();z.closeEntry();}}}
    void write(File f,String s)throws Exception{if(f.getParentFile()!=null)f.getParentFile().mkdirs();FileOutputStream o=new FileOutputStream(f);o.write(s.getBytes("UTF-8"));o.close();}
    String read(File f)throws Exception{ByteArrayOutputStream o=new ByteArrayOutputStream();FileInputStream in=new FileInputStream(f);byte[] b=new byte[8192];int n;while((n=in.read(b))>0)o.write(b,0,n);in.close();return o.toString("UTF-8");}
    void toast(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
}
