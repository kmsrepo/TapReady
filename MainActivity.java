package local.nfc.tapready;

import android.app.Activity;
import android.content.*;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.nfc.NfcAdapter;
import android.nfc.cardemulation.CardEmulation;
import android.os.*;
import android.text.*;
import android.util.Log;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import java.util.*;
import local.nfc.tapready.Discovery.Entry;

public final class MainActivity extends Activity {
  // Legacy shortcuts only. A scan never arms any service, including a favorite.
  private static final ComponentName ID = new ComponentName("kr.go.id.bmc",
      "kr.go.id.bmc.nfc.hostapdu.OfficialClaimHostApduService");
  private static final ComponentName RAIL = new ComponentName("com.korail.rail",
      "com.korail.rail.service.ApduService");
  private static final int BG=0xff0c1c2b, MINT=0xff8af2cc, SKY=0xff91cdfb,
      FG=0xfff4faf9, MUTE=0xffb5c9d8, SLATE=0xff1b3246;
  private final Handler main=new Handler(Looper.getMainLooper());
  private CardEmulation nfc;
  private boolean ko, active, held;
  private long deadline;
  private int generation;
  private LinearLayout root, rows;
  private ScrollView list;
  private TextView status, title, timer, detail;
  private EditText search;
  private SharedPreferences favorites;
  private List<Entry> entries;
  private ComponentName shortcut;
  private String tr(String k,String e){return ko?k:e;}
  private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
  private GradientDrawable round(int color){
    GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(16));return d;
  }
  private LinearLayout column(){LinearLayout v=new LinearLayout(this);v.setOrientation(LinearLayout.VERTICAL);return v;}
  private TextView text(LinearLayout col,String s,int sp,int color,int top,boolean bold){
    TextView t=new TextView(this);t.setText(s);t.setTextColor(color);t.setTextSize(sp);
    t.setPadding(0,dp(top),0,0);t.setLineSpacing(dp(2),1f);
    if(bold)t.setTypeface(Typeface.DEFAULT_BOLD);
    col.addView(t,new LinearLayout.LayoutParams(-1,-2));return t;
  }
  private Button button(String label,int bg,int fg){
    Button b=new Button(this);b.setText(label);b.setAllCaps(false);b.setTextSize(15);
    b.setTypeface(Typeface.DEFAULT_BOLD);b.setMinHeight(dp(48));b.setMinWidth(0);
    b.setPadding(dp(8),dp(8),dp(8),dp(8));b.setBackground(round(bg));b.setTextColor(fg);return b;
  }
  private LinearLayout header(){
    root.removeAllViews();
    LinearLayout h=new LinearLayout(this);h.setGravity(Gravity.CENTER_VERTICAL);root.addView(h,-1,-2);
    TextView name=text(h,"TapReady",25,FG,0,true);name.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1f));
    Button close=button(tr("종료","Close"),BG,MUTE);close.setOnClickListener(v->finish());h.addView(close);
    return h;
  }
  @Override protected void onCreate(Bundle state){
    super.onCreate(state);ko=Locale.getDefault().getLanguage().equals("ko");
    favorites=getSharedPreferences("favorites",MODE_PRIVATE);
    root=column();root.setBackgroundColor(BG);root.setFocusableInTouchMode(true);
    root.setOnApplyWindowInsetsListener((v,i)->{
      int pad=dp(18);v.setPadding(pad+i.getSystemWindowInsetLeft(),dp(8)+i.getSystemWindowInsetTop(),
          pad+i.getSystemWindowInsetRight(),dp(8)+i.getSystemWindowInsetBottom());return i;
    });
    getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
    setContentView(root);if(state==null)readShortcut(getIntent());
  }
  private void readShortcut(Intent i){
    String a=i.getAction();shortcut="local.nfc.tapready.RAIL".equals(a)?RAIL:
      "local.nfc.tapready.ID".equals(a)?ID:null;
  }
  @Override protected void onNewIntent(Intent i){
    super.onNewIntent(i);setIntent(i);readShortcut(i);if(active)discover();
  }
  @Override protected void onResume(){super.onResume();active=true;discover();}
  private void discover(){
    release();header();entries=null;
    final int token=generation;
    final ComponentName target=shortcut;shortcut=null;
    status=text(root,tr("NFC 서비스 검색 중…","Finding NFC services…"),14,MINT,6,true);
    status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
    text(root,tr("서비스를 눌러 30초간 선택하세요. 목록만으로 카드 활성 여부를 확인할 수 없습니다.",
        "Tap a service to prefer it for 30 seconds. A listing doesn’t mean a card is active."),14,MUTE,6,false);
    search=new EditText(this);search.setHint(tr("앱 또는 서비스 검색","Search apps or services"));
    search.setTextColor(FG);search.setHintTextColor(MUTE);search.setSingleLine();search.setTextSize(16);
    search.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
    search.setPadding(dp(14),dp(12),dp(14),dp(12));search.setBackground(round(SLATE));
    LinearLayout.LayoutParams edit=new LinearLayout.LayoutParams(-1,-2);edit.topMargin=dp(14);root.addView(search,edit);
    search.addTextChangedListener(new TextWatcher(){
      public void beforeTextChanged(CharSequence s,int a,int b,int c){} public void afterTextChanged(Editable e){}
      public void onTextChanged(CharSequence s,int a,int b,int c){if(entries!=null)render();}
    });
    list=new ScrollView(this);rows=column();list.addView(rows);root.addView(list,new LinearLayout.LayoutParams(-1,0,1f));
    root.requestFocus();
    new Thread(()->{
      try {
        List<Entry> found=Discovery.scan(getPackageManager());
        main.post(()->{
          if(!active||token!=generation||isFinishing())return;
          entries=found;Log.i("TapReady","Discovered HCE services: "+entries.size());
          if(target!=null){
            for(Entry e:found)if(e.id.equals(target)){choose(e);return;}
            Toast.makeText(this,tr("서비스를 찾지 못했습니다.","Shortcut service not found."),Toast.LENGTH_SHORT).show();
          }
          render();
        });
      } catch(RuntimeException e){main.post(()->{if(active&&token==generation)
        status.setText(tr("검색 실패. 앱을 다시 열어주세요.","Scan failed. Reopen to retry."));});}
    },"NFC-discovery").start();
  }
  private boolean favorite(Entry e){
    return favorites.getBoolean(e.id.flattenToString(),e.id.equals(ID)||e.id.equals(RAIL));
  }
  private void render(){
    String filter=search.getText().toString().trim().toLowerCase(Locale.ROOT);
    rows.removeAllViews();list.scrollTo(0,0);
    entries.sort(Comparator.comparing((Entry e)->!favorite(e))
        .thenComparing(e->!e.id.equals(ID)).thenComparing(e->!e.id.equals(RAIL))
        .thenComparing(e->e.app,String.CASE_INSENSITIVE_ORDER).thenComparing(e->e.id.flattenToString()));
    int count=0;boolean firstOther=true;
    for(Entry e:entries){
      String alias=e.id.equals(ID)?"gov id government id 공무원증":e.id.equals(RAIL)?"rail plus railplus 레일플러스":"";
      if(!e.keywords.contains(filter)&&!alias.contains(filter))continue;
      boolean fav=favorite(e);
      if(fav&&count==0)text(rows,tr("즐겨찾기","Favorites"),13,MINT,16,true);
      if(!fav&&firstOther){firstOther=false;text(rows,tr("서비스","Services"),13,SKY,16,true);}
      count++;
      LinearLayout row=new LinearLayout(this);row.setBackground(round(SLATE));row.setGravity(Gravity.CENTER_VERTICAL);
      LinearLayout.LayoutParams block=new LinearLayout.LayoutParams(-1,-2);block.topMargin=dp(8);rows.addView(row,block);
      LinearLayout data=column();data.setPadding(dp(14),dp(12),0,dp(12));
      String label=e.description.isEmpty()||e.description.equals(e.app)?e.app:e.app+" · "+e.description;
      text(data,label,16,FG,0,true).setMaxLines(2);
      text(data,e.simple,13,SKY,4,false);text(data,e.id.getPackageName(),12,MUTE,1,false);
      data.setOnClickListener(v->choose(e));data.setFocusable(true);
      data.setContentDescription(label+", "+e.id.flattenToString());
      row.addView(data,new LinearLayout.LayoutParams(0,-2,1f));
      Button star=button(fav?"★":"☆",SLATE,fav?MINT:MUTE);star.setTextSize(23);
      star.setContentDescription((fav?tr("즐겨찾기 해제: ","Unstar "):tr("즐겨찾기 추가: ","Star "))+label+" "+e.simple);
      star.setOnClickListener(v->{favorites.edit().putBoolean(e.id.flattenToString(),!fav).apply();render();});
      row.addView(star,dp(52),dp(54));
    }
    status.setText(ko?"NFC 서비스  ·  "+count+" / "+entries.size():"NFC services  ·  "+count+" / "+entries.size());
    if(count==0)text(rows,tr("일치하는 서비스가 없습니다.","No matching services."),16,MUTE,24,false);
  }
  private void choose(Entry e){
    if(!active||isFinishing())return;
    getSystemService(InputMethodManager.class).hideSoftInputFromWindow(root.getWindowToken(),0);
    release();header();
    getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    ScrollView sc=new ScrollView(this);LinearLayout panel=column();sc.addView(panel);root.addView(sc,-1,-1);
    text(panel,e.app,24,FG,26,true);
    if(!e.description.isEmpty()&&!e.app.equals(e.description))text(panel,e.description,18,SKY,6,true);
    text(panel,e.id.flattenToShortString(),13,MUTE,8,false);
    title=text(panel,tr("요청 중…","Requesting preference…"),20,MINT,28,true);
    title.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
    detail=text(panel,"",16,FG,10,false);timer=text(panel,"",15,MINT,18,true);
    Button again=button(tr("다시 준비","Prepare again"),MINT,BG);again.setOnClickListener(v->choose(e));
    Button back=button(tr("선택 해제 및 목록 보기","Release and show list"),SLATE,FG);back.setOnClickListener(v->discover());
    for(Button b:new Button[]{again,back}){
      LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(14);panel.addView(b,lp);
    }
    deadline=SystemClock.elapsedRealtime()+30000;tick();main.post(()->request(e,0));
  }
  private void request(Entry e,int attempt){
    if(!active||isFinishing()||held)return;
    try{
      NfcAdapter adapter=NfcAdapter.getDefaultAdapter(this);
      if(adapter==null||!adapter.isEnabled()){failed(tr("NFC를 켜주세요.","Enable NFC and try again."));return;}
      nfc=CardEmulation.getInstance(adapter);held=nfc.setPreferredService(this,e.id);
      if(!held&&attempt==0){main.postDelayed(()->request(e,1),350);return;}
      if(!held){failed(tr("공식 앱 및 NFC 설정을 확인하세요.","Check the official app and NFC settings."));return;}
      Log.i("TapReady","Preference accepted");title.setText(tr("우선 서비스 선택됨","Preference accepted"));
      detail.setText(tr("이 화면을 유지하세요. 카드 활성화와 인증은 공식 앱에서 진행하고, 결과는 단말기에서 확인하세요.",
          "Keep this screen open. Activation and authentication still require the official app. Check the reader for the result."));
    }catch(RuntimeException ex){failed(tr("Android에서 요청을 거부했습니다.","Android declined the request."));}
  }
  private void failed(String why){title.setText(tr("선택 실패","Not selected"));detail.setText(why);}
  private void tick(){if(!active)return;long left=(deadline-SystemClock.elapsedRealtime()+999)/1000;
    if(left<=0){finish();return;}timer.setText(ko?left+"초 후 종료":"Closes in "+left+" s");main.postDelayed(this::tick,500);}
  private void release(){
    generation++;main.removeCallbacksAndMessages(null);
    if(held){try{Log.i("TapReady","Released: "+nfc.unsetPreferredService(this));}
      catch(RuntimeException ex){Log.w("TapReady","Could not clear preference");}held=false;}
    getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
  }
  @Override protected void onPause(){active=false;release();super.onPause();}
}
