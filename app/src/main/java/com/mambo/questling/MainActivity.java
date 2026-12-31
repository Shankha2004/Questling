package com.mambo.questling;

import android.Manifest;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import android.view.*;
import android.widget.*;
import androidx.activity.ComponentActivity;
import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.camera.core.*;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.mlkit.vision.common.InputImage;
import com.google.mediapipe.framework.image.BitmapImageBuilder;
import com.google.mediapipe.framework.image.MPImage;
import com.google.mediapipe.tasks.core.BaseOptions;
import com.google.mediapipe.tasks.components.containers.NormalizedLandmark;
import com.google.mediapipe.tasks.vision.core.RunningMode;
import com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarker;
import com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarkerResult;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;
import java.io.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.*;
import org.json.JSONArray;
import org.json.JSONObject;

public class MainActivity extends ComponentActivity {
    private static final int BG=0xfff7f5e9, INK=0xff244238, MUTED=0xff66796c, GREEN=0xff448c63, DARK=0xff286b4b, PALE=0xffe4efdf, WHITE=0xfffffdf6, GOLD=0xffedb84e, LAV=0xffe9e0f5, RED=0xffa94945;
    private QuestStore store;
    private QuizKeyVault keyVault;
    private final ExecutorService aiExecutor=Executors.newSingleThreadExecutor();
    private int quoteIndex;
    private long backgroundAt=0;
    private TextView welcomeText;
    private WelcomeFace welcomeFace;
    private LinearLayout root,content,nav;
    private String page="Today";
    private int screenToken=0;
    private Quest active;
    private boolean quizPassed=false, attested=false,studyProofOk=false;
    private StudyReview.Check studyCheck;
    private EditText studyTopicInput,studyLinkInput,studyMaterialInput;
    private TextView studySourceStatus;
    private String loadedStudyLink="",loadedStudyText="";
    private final LinkedHashSet<String> studySourceHashes=new LinkedHashSet<>();
    private boolean studyBusy=false;
    private ActivityResultLauncher<String> sourcePicker;
    private File proofFile,captureFile;
    private String proofHash="";
    private double runKm=-1;
    private TextView proofStatus;
    private Button proofFinish;
    private CheckBox proofConfirm;
    private ImageView proofImage;
    private final ExecutorService io=Executors.newSingleThreadExecutor();
    private final ExecutorService cameraExecutor=Executors.newSingleThreadExecutor();
    private CameraSession live;
    private ActivityResultLauncher<String> permission;
    private ActivityResultLauncher<Uri> capture;
    private ActivityResultLauncher<String> picker;
    private CountDownTimer focusTimer;
    private long focusLeft=25*60000L;
    private boolean focusRunning=false;
    private long focusEnd=0;
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        store=new QuestStore(this);
        keyVault=new QuizKeyVault(this);
        quoteIndex=store.nextWelcome();
        getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
        permission=registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted->{
            if(active!=null&&active.workout()&&page.equals("Workout")){
                if(granted)openLive(active);else {toast("Camera access is required to verify a workout.");show("Today");}
            }else if(active!=null&&page.equals("Proof")&&granted)requestCapture();
            else if(!granted)toast("Camera permission was not granted. You can choose a photo instead.");
        });
        capture=registerForActivityResult(new ActivityResultContracts.TakePicture(),ok->{
            File f=captureFile;captureFile=null;
            if(ok&&f!=null&&f.exists()&&active!=null&&page.equals("Proof"))loadProof(Uri.fromFile(f),f);
            else if(f!=null)f.delete();
        });
        picker=registerForActivityResult(new ActivityResultContracts.GetContent(),uri->{if(uri!=null&&active!=null&&page.equals("Proof"))loadProof(uri,null);});
        sourcePicker=registerForActivityResult(new ActivityResultContracts.GetMultipleContents(),uris->{if(uris!=null&&!uris.isEmpty()&&page.equals("Study"))readStudyPages(uris);});
        getOnBackPressedDispatcher().addCallback(this,new OnBackPressedCallback(true){
            public void handleOnBackPressed(){if(page.equals("Today")){setEnabled(false);getOnBackPressedDispatcher().onBackPressed();setEnabled(true);}else show("Today");}
        });
        removeOldCache();
        if(b!=null&&"Proof".equals(b.getString("pendingPage"))){
            for(Quest q:store.quests())if(q.id.equals(b.getString("pendingId"))&&!store.completed(q.id)){
                quizPassed=b.getBoolean("quizPassed");
                if(q.quiz()){
                    String topic=b.getString("studyTopic","");ArrayList<String> anchors=b.getStringArrayList("studyAnchors"),related=b.getStringArrayList("studyRelated"),hashes=b.getStringArrayList("studyHashes");
                    if(!topic.isEmpty()&&anchors!=null&&related!=null&&hashes!=null)studyCheck=new StudyReview.Check(topic,anchors,related,hashes);
                    else quizPassed=false;
                }
                String name=b.getString("pendingCapture","");
                if(!name.isEmpty()&&name.equals(new File(name).getName()))captureFile=new File(new File(getCacheDir(),"capture"),name);
                if(!q.quiz()||quizPassed&&studyCheck!=null){showProof(q);return;}
            }
        }
        show("Today");
        if(!store.hasDisplayName())showNameDialog(true);
    }
    @Override protected void onSaveInstanceState(Bundle b){
        super.onSaveInstanceState(b);
        if(active!=null&&page.equals("Proof")){b.putString("pendingPage",page);b.putString("pendingId",active.id);b.putBoolean("quizPassed",quizPassed);if(captureFile!=null)b.putString("pendingCapture",captureFile.getName());
            if(studyCheck!=null){b.putString("studyTopic",studyCheck.topic);b.putStringArrayList("studyAnchors",studyCheck.anchors);b.putStringArrayList("studyRelated",studyCheck.related);b.putStringArrayList("studyHashes",studyCheck.sourceHashes);}
        }
    }
    @Override protected void onStop(){super.onStop();backgroundAt=SystemClock.elapsedRealtime();}
    @Override protected void onStart(){super.onStart();if(backgroundAt>0){
        quoteIndex=store.nextWelcome();backgroundAt=0;
        if(active==null&&("Today".equals(page)||"Quests".equals(page)||"Rewards".equals(page)||"History".equals(page))){
            if("Today".equals(page)&&welcomeText!=null){welcomeText.setText(WelcomeQuotes.LINES[quoteIndex]);welcomeFace.invalidate();}
            else show("Today");
        }
    }}
    private int dp(float a){return Math.round(a*getResources().getDisplayMetrics().density);}
    private void toast(String msg){Toast.makeText(this,msg,Toast.LENGTH_SHORT).show();}
    private GradientDrawable shape(int color,int stroke,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));if(stroke!=0)d.setStroke(dp(1.4f),stroke);return d;}
    private TextView txt(String s,int size,int color,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);t.setFontFeatureSettings("kern");if(bold)t.setTypeface(Typeface.create("sans-serif-medium",Typeface.BOLD));return t;}
    private LinearLayout col(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.HORIZONTAL);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    private void space(LinearLayout l,int n){View v=new View(this);l.addView(v,new LinearLayout.LayoutParams(1,dp(n)));}
    private void add(LinearLayout l,View v){l.addView(v,new LinearLayout.LayoutParams(-1,-2));}
    private void pad(View v,int n){v.setPadding(dp(n),dp(n),dp(n),dp(n));}
    private Button button(String s,int color,int text,Runnable action){
        Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setTextSize(16);b.setTypeface(Typeface.DEFAULT_BOLD);b.setTextColor(text);b.setBackground(shape(color,0,17));b.setMinHeight(dp(52));b.setMinimumHeight(dp(52));b.setPadding(dp(12),dp(8),dp(12),dp(8));b.setOnClickListener(v->action.run());return b;
    }
    private LinearLayout card(int color){LinearLayout l=col();pad(l,16);l.setBackground(shape(color,0xffdbe2d5,20));return l;}
    private void heading(String title,String subtitle){add(content,txt(title,29,INK,true));if(!subtitle.trim().isEmpty()){space(content,5);add(content,txt(subtitle,14,MUTED,false));}space(content,16);}
    private void base(String name,boolean tabs){
        screenToken++;stopCamera();stopFocus();getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        page=name;root=col();root.setBackgroundColor(BG);setContentView(root);
        ScrollView sc=new ScrollView(this);sc.setFillViewport(true);sc.setClipToPadding(false);content=col();content.setPadding(dp(19),dp(16),dp(19),dp(18));sc.addView(content,new ScrollView.LayoutParams(-1,-2));root.addView(sc,new LinearLayout.LayoutParams(-1,0,1));
        if(tabs){
            nav=row();nav.setPadding(dp(7),dp(6),dp(7),dp(8));nav.setBackground(shape(WHITE,0xffdbe2d5,0));root.addView(nav,new LinearLayout.LayoutParams(-1,dp(70)));
            String[] names={"Today","Quests","Rewards","History"};String[] icons={"🏠","🧭","🎁","📖"};
            for(int i=0;i<names.length;i++){final String p=names[i];LinearLayout tile=col();tile.setGravity(Gravity.CENTER);tile.setBackground(shape(name.equals(p)?PALE:WHITE,0,14));
                TextView ic=txt(icons[i],22,INK,false);ic.setGravity(Gravity.CENTER);TextView lab=txt(p,11,name.equals(p)?DARK:MUTED,true);lab.setGravity(Gravity.CENTER);add(tile,ic);add(tile,lab);nav.addView(tile,new LinearLayout.LayoutParams(0,-1,1));tile.setOnClickListener(v->show(p));}
        }
    }
    private void showNameDialog(boolean first){
        LinearLayout fields=col();pad(fields,18);add(fields,txt("What should Questling call you?",20,DARK,true));space(fields,7);
        add(fields,txt("Your display name stays on this device.",13,MUTED,false));space(fields,9);
        EditText name=input("Your name",first?"":store.displayName());name.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(40)});add(fields,name);
        AlertDialog d=new AlertDialog.Builder(this).setTitle(first?"Welcome, adventurer!":"Change your display name").setView(fields)
            .setPositiveButton("Let's go",null).setNegativeButton(first?"Use adventurer":"Cancel",(dialog,which)->{if(first){store.setDisplayName("");show("Today");}}).create();
        d.setCancelable(!first);d.setOnShowListener(v->d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(w->{
            if(!store.setDisplayName(name.getText().toString())){name.setError("Use a name up to 40 characters.");return;}d.dismiss();show("Today");
        }));d.show();
    }
    private void show(String name){
        clearEvidence();active=null;quizPassed=false;attested=false;studyCheck=null;studyBusy=false;focusLeft=25*60000L;
        base(name,true);
        switch(name){case "Quests":questsPage();break;case "Rewards":rewardsPage();break;case "History":historyPage();break;default:todayPage();}
    }
    private void todayPage(){
        int xp=store.xp(),level=xp/100+1;
        TextView tag=txt("QUESTLING  ·  YOUR PERSONAL RPG",12,DARK,true);add(content,tag);space(content,10);
        LinearLayout welcome=card(0xffffedc5);LinearLayout bubble=row();
        LinearLayout quoteWords=col();add(quoteWords,txt("A LITTLE HELLO ✨",11,0xff795817,true));space(quoteWords,6);
        welcomeText=txt(WelcomeQuotes.LINES[quoteIndex],18,INK,true);add(quoteWords,welcomeText);
        bubble.addView(quoteWords,new LinearLayout.LayoutParams(0,-2,1));welcomeFace=new WelcomeFace();bubble.addView(welcomeFace,new LinearLayout.LayoutParams(dp(85),dp(85)));add(welcome,bubble);add(content,welcome);space(content,18);
        heading("Hey, "+store.displayName()+"!","Small wins. Real progress. Your pace.");
        LinearLayout hero=card(PALE);LinearLayout h=row();LinearLayout words=col();
        add(words,txt("Level "+level+"  ·  "+levelTitle(level),17,DARK,true));space(words,6);
        add(words,txt(xp+" total XP",25,INK,true));add(words,txt((100-xp%100)+" XP to next level",13,MUTED,false));
        h.addView(words,new LinearLayout.LayoutParams(0,-2,1));Sprout mascot=new Sprout(store.outfit());h.addView(mascot,new LinearLayout.LayoutParams(dp(104),dp(110)));mascot.setOnClickListener(v->{mascot.animate().cancel();mascot.animate().scaleX(1.08f).scaleY(.92f).setDuration(110).withEndAction(()->mascot.animate().scaleX(1f).scaleY(1f).setDuration(150).start()).start();toast("One step at a time! 🌱");});add(hero,h);space(hero,10);
        ProgressBar bar=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);bar.setMax(100);bar.setProgress(xp%100);bar.setProgressTintList(android.content.res.ColorStateList.valueOf(GREEN));bar.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(0xffc9dac1));hero.addView(bar,new LinearLayout.LayoutParams(-1,dp(12)));add(content,hero);
        space(content,13);LinearLayout stats=row();stat(stats,"🎯 "+store.todayCount(),"Quests today");stat(stats,"🌱 "+store.activeDays(),"Active days");add(content,stats);
        space(content,20);add(content,txt("Today's quests",22,INK,true));space(content,4);add(content,txt("Choose a quest and earn XP after its check.",13,MUTED,false));space(content,10);
        List<Quest> qs=store.quests();
        int count=0;for(Quest q:qs)if(!store.completed(q.id)){questCard(q,false);if(++count==4)break;}
        if(count==0){LinearLayout c=card(WHITE);add(c,txt("All done for today! 🌿",18,DARK,true));add(c,txt("Take a breather. Tomorrow is a fresh day.",14,MUTED,false));add(content,c);space(content,12);}
        add(content,button("See all quests",GREEN,WHITE,()->show("Quests")));
        space(content,16);add(content,txt("Rest days count as caring for yourself. No streak penalties.",13,MUTED,false));
    }
    private void stat(LinearLayout row,String a,String b){LinearLayout c=card(WHITE);add(c,txt(a,21,INK,true));space(c,3);add(c,txt(b,12,MUTED,false));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMargins(dp(3),0,dp(3),0);row.addView(c,lp);}
    private String levelTitle(int l){return l>=12?"Forest guardian":l>=8?"Pathfinder":l>=4?"Leaf knight":"Sprout";}
    private void questCard(Quest q,boolean editable){
        boolean done=store.completed(q.id);LinearLayout c=card(done?PALE:WHITE);LinearLayout r=row();
        TextView icon=txt(q.icon(),26,INK,false);icon.setGravity(Gravity.CENTER);icon.setBackground(shape(q.workout()?PALE:q.quiz()?LAV:0xfffaefd1,0,16));r.addView(icon,new LinearLayout.LayoutParams(dp(54),dp(54)));
        LinearLayout words=col();words.setPadding(dp(12),0,dp(4),0);add(words,txt(q.title,18,INK,true));space(words,4);add(words,txt(q.detail(),12,MUTED,false));r.addView(words,new LinearLayout.LayoutParams(0,-2,1));
        TextView xp=txt(done?"✓":"+"+q.xp+" XP",14,done?DARK:0xffa76b14,true);r.addView(xp);add(c,r);space(c,12);
        Button go=button(done?"Completed today":"Start quest",done?0xffd1e5cd:GREEN,done?DARK:WHITE,()->begin(q));go.setEnabled(!done);add(c,go);
        if(done&&q.quiz()&&store.oldStudyCompleteToday(q.id)){space(c,7);add(c,button("Redo with new study check",PALE,DARK,()->new AlertDialog.Builder(this).setTitle("Redo today's study quest?").setMessage("This removes only this quest's old completion and XP for today so you can earn it again with relevant proof. Other progress stays.").setNegativeButton("Keep",null).setPositiveButton("Redo",(d,w)->{
            String file=store.undoOldStudyToday(q.id);if(file==null){toast("Could not reset the old completion.");return;}
            if(!file.isEmpty()&&file.equals(new File(file).getName()))new File(new File(getFilesDir(),"evidence"),file).delete();
            begin(q);
        }).show()));}

        if(editable){space(c,5);TextView edit=txt("Edit quest  ·  Hold to remove",12,MUTED,false);edit.setGravity(Gravity.CENTER);add(c,edit);edit.setOnClickListener(v->editQuest(q));edit.setOnLongClickListener(v->{new AlertDialog.Builder(this).setTitle("Remove this quest?").setMessage("Your existing XP and history stay.").setNegativeButton("Keep",null).setPositiveButton("Remove",(d,w)->{List<Quest> list=store.quests();list.removeIf(x->x.id.equals(q.id));if(store.saveQuests(list))show("Quests");else toast("Could not save.");}).show();return true;});}
        add(content,c);space(content,10);
    }
    private void questsPage(){
        heading("Quest board","A little stronger, a little smarter.");
        add(content,button("+ Create your own quest",DARK,WHITE,()->editQuest(null)));space(content,7);
        add(content,button("Optional AI quiz settings",PALE,DARK,()->aiSettings()));space(content,14);
        for(Quest q:store.quests())questCard(q,true);
    }
    private EditText input(String hint,String value){EditText e=new EditText(this);e.setHint(hint);e.setText(value);e.setTextColor(INK);e.setSingleLine(true);return e;}
    private Spinner spinner(String[] opts){Spinner s=new Spinner(this);ArrayAdapter<String>a=new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,opts);s.setAdapter(a);return s;}
    private void editQuest(Quest old){
        LinearLayout fields=col();pad(fields,17);ScrollView sv=new ScrollView(this);sv.addView(fields);
        String[] kinds={"PUSHUP","SQUAT","PLANK","JACK","STUDY","CODE","RUN","PHOTO"};
        String[] labels={"Push-ups","Squats","Plank (seconds)","Jumping jacks","Study","Coding / DSA","Running (km)","Other photo task"};
        EditText title=input("Quest name",old==null?"":old.title);
        add(fields,txt("Quest name",13,MUTED,true));add(fields,title);
        Spinner types=spinner(labels);add(fields,txt("Verification type",13,MUTED,true));add(fields,types);
        if(old!=null){for(int i=0;i<kinds.length;i++)if(kinds[i].equals(old.kind))types.setSelection(i);types.setEnabled(false);}
        LinearLayout targets=col();EditText goal=input("Target",old==null?"5":""+old.goal);goal.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);add(targets,txt("Reps / seconds / km (whole number)",12,MUTED,true));add(targets,goal);add(fields,targets);
        LinearLayout topics=col();add(topics,txt("Default study topic (optional)",13,MUTED,true));Spinner topic=spinner(QuizBank.TOPICS);add(topics,topic);
        if(old!=null)for(int i=0;i<QuizBank.TOPICS.length;i++)if(QuizBank.TOPICS[i].equals(old.topic)||old.topic.startsWith("AI: ")&&QuizBank.TOPICS[i].equals("AI-generated chapter"))topic.setSelection(i);
        EditText chapter=input("Chapter or concept (e.g. longest substring)",old!=null&&old.topic.startsWith("AI: ")?old.topic.substring(4):"");add(topics,chapter);
        EditText question=input("Specific question (optional for built-in topics)",old==null?"":old.prompt);
        EditText answer=input("Expected answer",old==null?"":old.answer);question.setSingleLine(false);answer.setSingleLine(false);
        add(topics,question);add(topics,answer);TextView topicNote=txt("",12,MUTED,false);add(topics,topicNote);add(fields,topics);
        Runnable topicVisibility=()->{boolean remote="AI-generated chapter".equals(topic.getSelectedItem().toString());chapter.setVisibility(remote?View.VISIBLE:View.GONE);question.setVisibility(View.GONE);answer.setVisibility(View.GONE);topicNote.setText("Choose the exact topic and optional study material before every review. No fixed random quiz.");};
        topic.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){public void onItemSelected(android.widget.AdapterView<?> a,View v,int p,long id){topicVisibility.run();}public void onNothingSelected(android.widget.AdapterView<?> a){}});topicVisibility.run();
        Runnable visibility=()->{int p=types.getSelectedItemPosition();targets.setVisibility(p<=3||p==6?View.VISIBLE:View.GONE);topics.setVisibility(p==4||p==5?View.VISIBLE:View.GONE);};
        types.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){public void onItemSelected(android.widget.AdapterView<?> a,View v,int p,long id){visibility.run();}public void onNothingSelected(android.widget.AdapterView<?> a){}});visibility.run();
        AlertDialog d=new AlertDialog.Builder(this).setTitle(old==null?"New quest":"Edit quest").setView(sv).setNegativeButton("Cancel",null).setPositiveButton("Save",null).create();d.setOnShowListener(v->d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(w->{
            String name=title.getText().toString().trim(),kind=kinds[types.getSelectedItemPosition()],top=topic.getSelectedItem().toString(),p=question.getText().toString().trim(),a=answer.getText().toString().trim();
            if(name.isEmpty()){title.setError("Enter a name");return;}
            int g=1;
            if(targets.getVisibility()==View.VISIBLE){try{g=Integer.parseInt(goal.getText().toString().trim());}catch(Exception ex){g=0;}if(g<1||g>300){goal.setError("Use 1 to 300");return;}}
            if(kind.equals("STUDY")||kind.equals("CODE")){
                if(top.equals("AI-generated chapter")){String ch=chapter.getText().toString().trim();if(ch.isEmpty()||ch.length()>180){chapter.setError("Enter a chapter name under 180 characters");return;}top="AI: "+ch;p="";a="";}
                else {p="";a="";}
            }else{top="";p="";a="";}
            Quest q=new Quest(old==null?UUID.randomUUID().toString():old.id,name,kind,g,old==null?(kind.equals("PHOTO")?20:kind.equals("CODE")||kind.equals("RUN")?50:40):old.xp,top,p,a);
            List<Quest> list=store.quests();if(old==null)list.add(q);else for(int i=0;i<list.size();i++)if(list.get(i).id.equals(old.id))list.set(i,q);
            if(store.saveQuests(list)){d.dismiss();show("Quests");}else toast("Could not save quest.");
        }));d.show();
    }
    private void begin(Quest q){
        if(store.completed(q.id)){toast("You've already completed this quest today.");return;}
        active=q;quizPassed=false;attested=false;studyCheck=null;studyBusy=false;clearEvidence();
        if(q.workout())workoutIntro(q);
        else if(q.quiz())studyIntro(q);
        else showProof(q);
    }
    private void back(String label){add(content,button("‹ "+label,PALE,DARK,()->show("Today")));space(content,12);}
    private void workoutIntro(Quest q){
        base("Workout",false);back("Quest board");heading(q.title,q.detail());
        LinearLayout c=card(PALE);add(c,txt("Camera check",21,DARK,true));space(c,8);
        add(c,txt(q.kind.equals("PUSHUP")?"Prop your phone in front of you, low to the floor. Face the camera in your starting push-up position. Only both shoulders need to be visible. Keep them centered with space below for the downward movement.":q.kind.equals("PLANK")?"Prop the phone low in front of you, just like push-ups. Keep both shoulders visible, level and centered. Your legs do not need to be in the frame.":q.kind.equals("JACK")?"Face the phone. Keep both shoulders and hands visible, including when your hands are overhead. If your feet also fit in frame, the app checks them too. Choose Arms only if you cannot fit your feet in frame. Start with feet together and arms down.":"Place your phone sideways to your body (side view). Keep shoulders, hips, knees and ankles in view. Use a stable surface and good light.",15,INK,false));space(c,10);
        add(c,txt(q.kind.equals("PUSHUP")?"Start with straight arms and hold briefly to set your top line. Lower both shoulders to the bottom line and return to the top. This estimates reps from shoulders; it cannot confirm lower-body form.":q.kind.equals("PLANK")?"Get into your plank with a straight body and hold still to set the shoulder guide. The timer runs only when your shoulders stay aligned. A sustained loss of alignment resets it. Lower-body form is not checked.":q.kind.equals("SQUAT")?"Stand tall, lower into a controlled squat, then stand fully again.":"Raise both hands overhead, spread your feet, then return. Auto mode checks feet when visible at the start. Arms-only mode estimates reps from both hands without verifying feet.",14,MUTED,false));space(c,10);add(c,txt("No video is recorded or uploaded. The model estimates posture and can be wrong. Stop if uncomfortable or in pain.",13,MUTED,false));add(content,c);
        space(content,16);add(content,button("Open live camera",GREEN,WHITE,()->{
            if(checkSelfPermission(Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED)openLive(q);else permission.launch(Manifest.permission.CAMERA);
        }));
    }
    private void openLive(Quest q){
        base("Workout",false);active=q;back("Cancel session");heading(q.title,"Complete "+q.goal+(q.kind.equals("PLANK")?" aligned seconds":" full reps")+".");
        LinearLayout score=card(PALE);TextView ctr=txt("0 / "+q.goal,34,DARK,true);ctr.setGravity(Gravity.CENTER);add(score,ctr);ProgressBar p=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);p.setMax(q.goal);p.setProgressTintList(android.content.res.ColorStateList.valueOf(GREEN));add(score,p);add(content,score);
        TextView status=txt("Starting camera…",17,MUTED,true);space(content,8);add(content,status);
        if(q.kind.equals("JACK")){
            Button mode=button("Tracking: Auto (arms + visible feet)",PALE,DARK,()->{});
            mode.setOnClickListener(v->{if(live!=null){boolean armsOnly=live.toggleJackMode();mode.setText(armsOnly?"Tracking: Arms only (tap for Auto)":"Tracking: Auto (arms + visible feet)");}});
            space(content,8);add(content,mode);
        }
        if(q.kind.equals("PUSHUP")){space(content,8);add(content,button("Recalibrate shoulder lines",PALE,DARK,()->{if(live!=null)live.recalibrate();}));}
        space(content,12);PreviewView view=new PreviewView(this);view.setImplementationMode(PreviewView.ImplementationMode.COMPATIBLE);view.setScaleType(PreviewView.ScaleType.FIT_CENTER);view.setBackgroundColor(0xff15241d);FrameLayout previewBox=new FrameLayout(this);previewBox.addView(view,new FrameLayout.LayoutParams(-1,-1));PoseGuideView guides=new PoseGuideView(this,PoseEngine.Kind.valueOf(q.kind));previewBox.addView(guides,new FrameLayout.LayoutParams(-1,-1));content.addView(previewBox,new LinearLayout.LayoutParams(-1,dp(q.kind.equals("JACK")?460:q.kind.equals("PUSHUP")?365:310)));space(content,9);
        space(content,6);add(content,txt(q.kind.equals("PLANK")?"Green = shoulders aligned; timer runs. Amber = adjust position.":q.kind.equals("JACK")?"Green = tracking. Follow the overhead and hands-down feedback.":"Green lines = aligned. Amber = adjust position. Complete both endpoints for a rep.",13,MUTED,false));
        space(content,12);Button flip=button("Switch camera",PALE,DARK,()->{if(live!=null)live.flip();});add(content,flip);
        if(q.kind.equals("PLANK")){space(content,8);add(content,button("Recalibrate shoulder lines",PALE,DARK,()->{if(live!=null)live.recalibrate();}));}
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        live=new CameraSession(q,view,guides,ctr,status,p);live.start();
    }
    private final class CameraSession{
        final Quest q;final PreviewView view;final PoseGuideView guides;final TextView count,status;final ProgressBar progress;
        final PoseEngine engine;
        // MediaPipe is created, used and disposed on the same analyzer worker.
        PoseLandmarker detector;
        long lastTimestamp=0;
        ProcessCameraProvider provider;ImageAnalysis analysis;boolean front=true;volatile boolean closed=false;volatile int generation=0;
        volatile long acceptAfter=0;
        CameraSession(Quest q,PreviewView v,PoseGuideView g,TextView c,TextView s,ProgressBar p){this.q=q;view=v;guides=g;count=c;status=s;progress=p;engine=new PoseEngine(PoseEngine.Kind.valueOf(q.kind),q.goal);}
        void start(){
            int gen=++generation;
            view.post(()->{
                if(closed||gen!=generation)return;
                ListenableFuture<ProcessCameraProvider> future=ProcessCameraProvider.getInstance(MainActivity.this);
                future.addListener(()->{if(closed||gen!=generation)return;try{
                    provider=future.get();provider.unbindAll();
                    CameraSelector selector=front?CameraSelector.DEFAULT_FRONT_CAMERA:CameraSelector.DEFAULT_BACK_CAMERA;
                    if(!provider.hasCamera(selector)){front=!front;selector=front?CameraSelector.DEFAULT_FRONT_CAMERA:CameraSelector.DEFAULT_BACK_CAMERA;}
                    boolean mirror=front;
                    Preview preview=new Preview.Builder().build();preview.setSurfaceProvider(view.getSurfaceProvider());
                    boolean portraitTracking=q.kind.equals("PUSHUP")||q.kind.equals("JACK");
                    analysis=new ImageAnalysis.Builder().setTargetResolution(portraitTracking?new android.util.Size(480,640):new android.util.Size(640,480)).setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build();
                    analysis.setAnalyzer(cameraExecutor,image->analyze(image,gen,mirror));
                    ViewPort viewport=view.getViewPort();
                    if(viewport!=null)provider.bindToLifecycle(MainActivity.this,selector,new UseCaseGroup.Builder().setViewPort(viewport).addUseCase(preview).addUseCase(analysis).build());
                    else provider.bindToLifecycle(MainActivity.this,selector,preview,analysis);
                    status.setText(q.kind.equals("PUSHUP")?"Show both shoulders; hold the top position.":q.kind.equals("PLANK")?"Show both shoulders; hold your plank position.":q.kind.equals("JACK")?"Start with hands down and feet together.":"Step into frame.");
                }catch(Exception e){status.setText("Camera unavailable. Check permission or try the other camera.");}},ContextCompat.getMainExecutor(MainActivity.this));
            });
        }
        void analyze(ImageProxy image,int gen,boolean mirror){
            if(closed||generation!=gen){image.close();return;}
            Bitmap original=null,cropped=null,upright=null;
            MPImage mpImage=null;
            long timestamp=SystemClock.elapsedRealtime();
            try{
                if(detector==null){
                    PoseLandmarker.PoseLandmarkerOptions options=PoseLandmarker.PoseLandmarkerOptions.builder()
                        .setBaseOptions(BaseOptions.builder().setModelAssetPath(q.kind.equals("JACK")?"pose_landmarker_lite.task":"pose_landmarker_full.task").build())
                        .setRunningMode(RunningMode.VIDEO).setNumPoses(1)
                        .setMinPoseDetectionConfidence(q.kind.equals("PUSHUP")||q.kind.equals("JACK")?.30f:.35f)
                        .setMinPosePresenceConfidence(q.kind.equals("PUSHUP")||q.kind.equals("JACK")?.30f:.35f)
                        .setMinTrackingConfidence(.35f).build();
                    detector=PoseLandmarker.createFromOptions(MainActivity.this,options);
                }
                original=image.toBitmap();
                Rect rect=image.getCropRect();
                cropped=Bitmap.createBitmap(original,rect.left,rect.top,rect.width(),rect.height());
                Matrix rotation=new Matrix();rotation.postRotate(image.getImageInfo().getRotationDegrees());
                upright=Bitmap.createBitmap(cropped,0,0,cropped.getWidth(),cropped.getHeight(),rotation,true);
                int width=upright.getWidth(),height=upright.getHeight();
                mpImage=new BitmapImageBuilder(upright).build();
                lastTimestamp=Math.max(timestamp,lastTimestamp+1);
                PoseLandmarkerResult pose=detector.detectForVideo(mpImage,lastTimestamp);
                PoseEngine.P[] pts=new PoseEngine.P[33];
                if(!pose.landmarks().isEmpty()){
                    java.util.List<NormalizedLandmark> landmarks=pose.landmarks().get(0);
                    for(int i=0;i<Math.min(33,landmarks.size());i++){
                        NormalizedLandmark l=landmarks.get(i);
                        double confidence=Math.min(l.visibility().orElse(1f),l.presence().orElse(1f));
                        if(l.x()<0||l.x()>1||l.y()<0||l.y()>1)confidence=0;
                        pts[i]=new PoseEngine.P(l.x()*width,l.y()*height,confidence);
                    }
                }
                PoseEngine.Frame frame=new PoseEngine.Frame(pts,width,height);
                runOnUiThread(()->{
                    if(closed||gen!=generation||live!=this||timestamp<acceptAfter||!getLifecycle().getCurrentState().isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED))return;
                    PoseEngine.Result result=engine.update(frame,timestamp);
                    count.setText(result.count+" / "+q.goal);progress.setProgress(result.count);status.setText(result.message);status.setTextColor(result.valid?DARK:RED);
                    guides.update(frame,result,mirror,engine);
                    if(result.done){close();live=null;award(q,"live camera",null,null);}
                });
            }catch(Exception e){
                runOnUiThread(()->{if(!closed&&gen==generation){engine.interrupt();guides.clear();status.setText("Pose detection paused. Try better lighting or reopen the camera.");status.setTextColor(RED);}});
            }finally{
                if(mpImage!=null)mpImage.close();
                if(upright!=null&&upright!=cropped&&upright!=original)upright.recycle();
                if(cropped!=null&&cropped!=original)cropped.recycle();
                if(original!=null)original.recycle();
                image.close();
            }
        }
        boolean toggleJackMode(){
            acceptAfter=SystemClock.elapsedRealtime();
            boolean armsOnly=!engine.jackArmsOnly();engine.setJackArmsOnly(armsOnly);guides.clear();
            status.setText(armsOnly?"Arms-only estimate. Start with both hands down.":"Auto mode. Start with hands down and feet together.");
            return armsOnly;
        }
        void recalibrate(){acceptAfter=SystemClock.elapsedRealtime();engine.recalibrate();guides.clear();status.setText(q.kind.equals("PLANK")?"Hold your plank position to set the shoulder guide.":"Hold straight arms to set your top line again.");}
        void flip(){if(closed)return;engine.recalibrate();guides.clear();front=!front;start();}
        void pause(){acceptAfter=SystemClock.elapsedRealtime();engine.interrupt();guides.clear();status.setText("Session paused. Get back into position.");}
        void close(){if(closed)return;closed=true;generation++;if(analysis!=null)analysis.clearAnalyzer();if(provider!=null)provider.unbindAll();cameraExecutor.execute(()->{if(detector!=null){detector.close();detector=null;}});}
    }
    private void stopCamera(){if(live!=null){live.close();live=null;}}
    @Override protected void onPause(){super.onPause();if(live!=null)live.pause();}
    private void studyIntro(Quest q){
        base("Study",false);active=q;back("Quest board");heading(q.title,"What did you actually study today?");
        studyCheck=null;quizPassed=false;studyBusy=false;loadedStudyLink="";loadedStudyText="";studySourceHashes.clear();
        LinearLayout fields=card(WHITE);add(fields,txt("1  ·  Your learning topic",19,DARK,true));space(fields,6);
        String defaultTopic=q.topic.startsWith("AI: ")?q.topic.substring(4):q.topic;
        studyTopicInput=input(q.kind.equals("CODE")?"e.g. Binary search, sliding window":"e.g. TCP handshake, photosynthesis",StudyReview.broad(defaultTopic)?"":defaultTopic);
        add(fields,studyTopicInput);space(fields,10);
        add(fields,txt("2  ·  Study material (optional)",19,DARK,true));space(fields,6);
        studyLinkInput=input("Paste website or video link (HTTPS)","");studyLinkInput.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_URI);add(fields,studyLinkInput);space(fields,7);
        add(fields,button("Read website / video captions",PALE,DARK,()->readStudyLink(false,false)));space(fields,7);
        add(fields,button("Add photo(s) of book pages",PALE,DARK,()->{if(!studyBusy)sourcePicker.launch("image/*");}));space(fields,7);
        studyMaterialInput=input("Or paste notes / video transcript here","");studyMaterialInput.setSingleLine(false);studyMaterialInput.setMinLines(4);studyMaterialInput.setGravity(Gravity.TOP|Gravity.START);add(fields,studyMaterialInput);space(fields,5);
        studySourceStatus=txt("Web text and book-page text are read on your phone. For videos, public captions are used when available. If inaccessible, paste the transcript or key notes.",13,MUTED,false);add(fields,studySourceStatus);add(content,fields);space(content,12);
        LinearLayout c=card(LAV);add(c,txt("Optional focus timer",21,INK,true));space(c,7);add(c,txt("Already finished studying? Skip the timer and start your review.",14,MUTED,false));space(c,12);
        TextView timer=txt("25:00",42,INK,true);timer.setGravity(Gravity.CENTER);add(c,timer);space(c,8);
        final Button[] control=new Button[1];control[0]=button("Start focus timer",DARK,WHITE,()->{
            if(focusRunning){stopFocus();control[0].setText("Resume timer");}
            else{if(focusLeft<=0)focusLeft=25*60000;focusEnd=SystemClock.elapsedRealtime()+focusLeft;focusRunning=true;control[0].setText("Pause timer");
                focusTimer=new CountDownTimer(focusLeft,250){public void onTick(long ms){focusLeft=Math.max(0,focusEnd-SystemClock.elapsedRealtime());timer.setText(String.format(Locale.US,"%02d:%02d",focusLeft/60000,(focusLeft/1000)%60));}public void onFinish(){focusRunning=false;focusLeft=0;timer.setText("Done!");control[0].setText("Restart timer");toast("Focus time finished. Ready for your quiz?");}}.start();}
        });add(c,control[0]);add(content,c);space(content,16);
        add(content,button("Start topic review",GREEN,WHITE,()->prepareStudyReview(false)));space(content,8);
        add(content,button("Generate online question",PALE,DARK,()->prepareStudyReview(true)));space(content,7);
        add(content,txt("Offline questions come from an exact known topic or the material you add. Online generation sends the topic and extracted/pasted source text to Groq only when you choose it; photos remain on your phone.",12,MUTED,false));
    }
    private String studyMaterial(){
        String manual=studyMaterialInput==null?"":studyMaterialInput.getText().toString().trim();
        String link=studyLinkInput==null?"":studyLinkInput.getText().toString().trim();
        String site=link.equals(loadedStudyLink)?loadedStudyText:"";
        String m=(manual+"\n"+site).trim();
        return m.substring(0,Math.min(m.length(),StudyReview.MAX_MATERIAL));
    }
    private void readStudyLink(boolean thenReview,boolean online){
        if(studyBusy||!page.equals("Study"))return;
        String link=studyLinkInput.getText().toString().trim();
        if(link.isEmpty()){studyLinkInput.setError("Paste a website or video link");return;}
        studyBusy=true;int token=screenToken;studySourceStatus.setText(StudyLink.video(link)?"Checking for publicly accessible captions…":"Reading public webpage…");
        aiExecutor.execute(()->{try{
            String text=StudyLink.read(link);
            runOnUiThread(()->{if(token!=screenToken||!page.equals("Study"))return;studyBusy=false;
                if(!link.equals(studyLinkInput.getText().toString().trim()))return;
                loadedStudyLink=link;loadedStudyText=text;studySourceStatus.setText((StudyLink.video(link)?"Public video captions ready (":"Webpage text ready (")+text.length()+" characters). Your question will use this material.");
                if(thenReview)generateStudyReview(online);
            });
        }catch(Exception e){
            runOnUiThread(()->{if(token!=screenToken||!page.equals("Study"))return;studyBusy=false;String msg=e.getMessage();studySourceStatus.setText(msg!=null&&msg.length()<200?msg:"Could not read the page. Paste the relevant study text instead.");
                if(thenReview&&StudyReview.words(studyMaterial()).size()>=6)generateStudyReview(online);
            });
        }});
    }
    private String imageHash(Uri uri)throws Exception{
        MessageDigest md=MessageDigest.getInstance("SHA-256");long total=0;
        try(InputStream in=getContentResolver().openInputStream(uri)){
            if(in==null)throw new IOException("Image unavailable.");byte[] bytes=new byte[32768];int n;
            while((n=in.read(bytes))!=-1){total+=n;if(total>20L*1024*1024)throw new IOException("Use images under 20 MB.");md.update(bytes,0,n);}
        }
        StringBuilder out=new StringBuilder();for(byte b:md.digest())out.append(String.format(Locale.US,"%02x",b&255));return out.toString();
    }
    private void readStudyPages(List<Uri> uris){
        if(studyBusy||!page.equals("Study"))return;studyBusy=true;int token=screenToken;ArrayList<Uri> selected=new ArrayList<>(uris.subList(0,Math.min(6,uris.size())));
        studySourceStatus.setText("Reading "+selected.size()+" book page(s) on device…");
        io.execute(()->{
            StringBuilder extracted=new StringBuilder();ArrayList<String> hashes=new ArrayList<>();int success=0;
            TextRecognizer recognizer=TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);
            try{for(Uri uri:selected){try{
                String hash=imageHash(uri);InputImage image=InputImage.fromFilePath(MainActivity.this,uri);
                String text=com.google.android.gms.tasks.Tasks.await(recognizer.process(image),20,TimeUnit.SECONDS).getText();
                if(StudyReview.words(text).size()>=4){extracted.append("\n").append(text);hashes.add(hash);success++;}
            }catch(Exception ignored){}if(extracted.length()>StudyReview.MAX_MATERIAL)break;}}
            finally{recognizer.close();}
            final int read=success;final String text=extracted.toString();
            runOnUiThread(()->{if(token!=screenToken||!page.equals("Study"))return;studyBusy=false;
                if(read==0){studySourceStatus.setText("No readable text in those pages. Try brighter, closer photos.");return;}
                String combined=(studyMaterialInput.getText().toString()+"\n"+text).trim();studyMaterialInput.setText(combined.substring(0,Math.min(combined.length(),StudyReview.MAX_MATERIAL)));studySourceHashes.addAll(hashes);
                studySourceStatus.setText(read+" page(s) read. Check the extracted text above before starting the quiz.");
            });
        });
    }
    private void prepareStudyReview(boolean online){
        if(studyBusy||!page.equals("Study"))return;
        String topic=studyTopicInput.getText().toString().trim(),link=studyLinkInput.getText().toString().trim();
        if(topic.length()>180||StudyReview.broad(topic)){studyTopicInput.setError("Enter the specific concept or chapter you studied");return;}
        if(!link.isEmpty()&&!link.equals(loadedStudyLink)){readStudyLink(true,online);return;}
        generateStudyReview(online);
    }
    private void generateStudyReview(boolean online){
        final Quest q=active;final String topic=studyTopicInput.getText().toString().trim(),source=studyMaterial();
        if(q==null||StudyReview.broad(topic)||topic.length()>180){studyTopicInput.setError("Enter a specific topic");return;}
        String link=studyLinkInput.getText().toString().trim();
        if(!link.isEmpty()&&StudyReview.words(source).size()<6){studySourceStatus.setText("Add source text or book pages before reviewing this link.");return;}
        if(!source.isEmpty()&&(StudyReview.words(source).size()<6||!StudyReview.topicRelated(source,topic))){studySourceStatus.setText("The provided text doesn't clearly match “"+topic+"”. Add relevant notes or clearer pages.");return;}
        ArrayList<String> hashes=new ArrayList<>(studySourceHashes);
        if(!online){
            QuizBank.Question qu=source.isEmpty()?StudyReview.topicQuestion(topic):StudyReview.sourceQuestion(topic,source);
            if(qu==null){studySourceStatus.setText(source.isEmpty()?"No offline question for this exact topic yet. Add your notes, a webpage or book pages, or choose online generation.":"Not enough matching source text to create a question. Add a few sentences about your specific topic.");return;}
            showStudyQuiz(q,topic,source,hashes,qu,false);return;
        }
        String key=keyVault.read();if(key==null){aiSettings();studySourceStatus.setText("Add your Groq key to generate online questions, or use the offline source review.");return;}
        int token=screenToken;studyBusy=true;studySourceStatus.setText("Generating a question from your topic and material…");
        aiExecutor.execute(()->{try{
            QuizBank.Question qu=GroqQuiz.fetch(topic,source,key);
            runOnUiThread(()->{if(token==screenToken&&page.equals("Study")){studyBusy=false;showStudyQuiz(q,topic,source,hashes,qu,true);}});
        }catch(Exception e){runOnUiThread(()->{if(token==screenToken&&page.equals("Study")){studyBusy=false;String msg=e.getMessage();studySourceStatus.setText(msg!=null&&msg.length()<150?msg:"Could not generate a question. Use offline review or retry.");}});}});
    }
    private void showStudyQuiz(Quest q,String topic,String source,List<String> hashes,QuizBank.Question qu,boolean ai){
        studyCheck=StudyReview.createCheck(topic,source,qu,hashes,qu.evidenceKeywords);quizPassed=false;
        base("Quiz",false);active=q;back("Quit review");heading("Knowledge check",topic);
        add(content,txt(source.isEmpty()?"Question based on your chosen topic.":"Question based on the study text you provided.",13,MUTED,true));space(content,9);
        renderQuiz(q,qu,ai);
    }
    private void stopFocus(){if(focusRunning)focusLeft=Math.max(0,focusEnd-SystemClock.elapsedRealtime());focusRunning=false;if(focusTimer!=null){focusTimer.cancel();focusTimer=null;}}
    private void aiSettings(){
        LinearLayout c=col();pad(c,16);
        add(c,txt("Optional online questions use Groq with your local key. If you choose online generation, your entered topic and readable study text are sent. No proof photos, workout video or history are sent. Free-tier limits apply; paid usage may incur charges.",14,INK,false));space(c,8);
        add(c,txt(keyVault.read()==null?"No API key configured.":"A key is already stored securely on this device.",13,DARK,true));space(c,5);
        EditText key=input("Paste Groq API key on this phone","");key.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);add(c,key);
        add(c,txt("Get a key at console.groq.com/keys. Never paste it in our chat. Offline quests don't require a key.",12,MUTED,false));
        AlertDialog d=new AlertDialog.Builder(this).setTitle("AI quiz settings").setView(c).setNegativeButton("Close",null).setNeutralButton("Clear key",(a,b)->{keyVault.clear();toast("AI key removed.");}).setPositiveButton("Save locally",null).create();
        d.setOnShowListener(v->d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(w->{if(keyVault.save(key.getText().toString())){key.setText("");d.dismiss();toast("Key stored on this phone.");}else key.setError("Could not save a valid key. Try again.");}));d.show();
    }
    private void renderQuiz(Quest q,QuizBank.Question qu,boolean ai){
        LinearLayout c=card(LAV);add(c,txt(qu.prompt,21,INK,true));space(c,14);
        TextView response=txt("",14,RED,true);
        if(qu.options.isEmpty()){
            EditText a=input("Your answer","");a.setSingleLine(false);add(c,a);space(c,8);add(c,button("Check answer",DARK,WHITE,()->{if(qu.correct(a.getText().toString())){quizPassed=true;showProof(q);}else response.setText("Not quite. Review your material and try the missing term again.");}));
        }else for(String option:qu.options){add(c,button(option,WHITE,INK,()->{if(qu.correct(option)){quizPassed=true;showProof(q);}else response.setText("Not quite. Take a moment and try again.");}));space(c,8);}
        add(c,response);add(content,c);space(content,15);add(content,txt(ai?"AI-generated answer; check it against your notes if in doubt.":"This offline quiz checks one concept; it cannot prove an entire study session.",13,MUTED,false));
        space(content,9);add(content,button("Choose another topic or question",PALE,DARK,()->studyIntro(q)));
    }
    private void showProof(Quest q){
        if(q.quiz()&&(!quizPassed||studyCheck==null)){studyIntro(q);return;}
        base("Proof",false);active=q;studyProofOk=false;back("Cancel");heading(q.kind.equals("RUN")?"Running evidence":"Add your proof",q.quiz()?studyCheck.topic:q.title);
        LinearLayout c=card(WHITE);
        add(c,txt(q.quiz()?"✓ Quiz passed!":q.kind.equals("RUN")?"Activity screenshot":"Take or choose a photo",19,DARK,true));space(c,7);
        String tip=q.kind.equals("RUN")?"Select a Strava or similar running screenshot showing at least "+q.goal+" km. On-device OCR reads the distance; you confirm it's your run. This is not a Strava account integration.":q.quiz()?"Show your own readable notes, worked solution or code about “"+studyCheck.topic+"”. An unrelated image or the same page photo used as source will not pass.":"Show the finished task, such as your tidy desk or completed journal. A photo is self-attested.";
        add(c,txt(tip,14,MUTED,false));space(c,10);
        proofImage=new ImageView(this);proofImage.setScaleType(ImageView.ScaleType.FIT_CENTER);proofImage.setBackground(shape(PALE,0,16));c.addView(proofImage,new LinearLayout.LayoutParams(-1,dp(190)));
        space(c,10);if(!q.kind.equals("RUN")){add(c,button("Take a photo",GREEN,WHITE,()->{if(checkSelfPermission(Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED)requestCapture();else permission.launch(Manifest.permission.CAMERA);}));space(c,7);}
        add(c,button("Choose image",PALE,DARK,()->picker.launch("image/*")));space(c,10);
        proofStatus=txt("No proof selected.",14,MUTED,true);add(c,proofStatus);
        CheckBox confirm=new CheckBox(this);proofConfirm=confirm;confirm.setText("This is my own completed task today.");confirm.setTextColor(INK);confirm.setChecked(false);confirm.setOnCheckedChangeListener((v,is)->{attested=is;updateProofButton();});add(c,confirm);add(content,c);space(content,14);
        proofFinish=button("Claim "+q.xp+" XP",GREEN,WHITE,()->finishEvidence(q));proofFinish.setEnabled(false);proofFinish.setAlpha(.45f);add(content,proofFinish);space(content,8);add(content,txt("Photos stay on your phone. Identical evidence cannot earn XP twice.",12,MUTED,false));
    }
    private void requestCapture(){
        try{File dir=new File(getCacheDir(),"capture");dir.mkdirs();captureFile=File.createTempFile("photo-",".jpg",dir);Uri u=FileProvider.getUriForFile(this,getPackageName()+".files",captureFile);capture.launch(u);}catch(Exception e){toast("Could not open camera. Choose an image instead.");}
    }
    private int evidenceGeneration=0;
    private void loadProof(Uri uri,File source){
        clearEvidence();attested=false;if(proofConfirm!=null)proofConfirm.setChecked(false);final int token=screenToken,gen=++evidenceGeneration;final Quest q=active;
        proofImage.setImageDrawable(null);proofStatus.setTextColor(MUTED);proofStatus.setText("Checking image…");updateProofButton();
        io.execute(()->{
            File dest=null;try{
                File dir=new File(getCacheDir(),"proof");dir.mkdirs();dest=File.createTempFile("proof-",".image",dir);
                MessageDigest md=MessageDigest.getInstance("SHA-256");long total=0;
                try(InputStream in=getContentResolver().openInputStream(uri);OutputStream out=new FileOutputStream(dest)){
                    if(in==null)throw new IOException("Image not available");
                    byte[] buf=new byte[32768];int n;while((n=in.read(buf))!=-1){total+=n;if(total>20L*1024*1024)throw new IOException("Image must be smaller than 20 MB");out.write(buf,0,n);md.update(buf,0,n);}
                }
                if(total<20)throw new IOException("File is empty");BitmapFactory.Options bounds=new BitmapFactory.Options();bounds.inJustDecodeBounds=true;BitmapFactory.decodeFile(dest.getPath(),bounds);if(bounds.outWidth<1||bounds.outHeight<1)throw new IOException("Choose a valid image");
                BitmapFactory.Options options=new BitmapFactory.Options();options.inSampleSize=1;while(Math.max(bounds.outWidth,bounds.outHeight)/options.inSampleSize>1500)options.inSampleSize*=2;Bitmap bmp=BitmapFactory.decodeFile(dest.getPath(),options);if(bmp==null)throw new IOException("Could not read image");
                StringBuilder hash=new StringBuilder();for(byte b:md.digest())hash.append(String.format(Locale.US,"%02x",b&255));
                final String key=hash.toString();final File result=dest;final Bitmap image=bmp;
                runOnUiThread(()->{
                    if(token!=screenToken||gen!=evidenceGeneration){result.delete();return;}
                    if(store.usedProof(key)){result.delete();proofStatus.setText("This exact image was already used.");return;}
                    proofFile=result;proofHash=key;proofImage.setImageBitmap(image);
                    if(q.kind.equals("RUN"))readDistance(result,q,token,gen);
                    else if(q.quiz())readStudyEvidence(result,q,token,gen,key);
                    else {proofStatus.setText("Photo attached. Confirm it is your work.");updateProofButton();}
                });
            }catch(Exception e){if(dest!=null)dest.delete();String msg=e.getMessage();runOnUiThread(()->{if(token==screenToken&&gen==evidenceGeneration)proofStatus.setText("Could not use image. "+(msg==null?"Try a different one.":msg));});}
            finally{if(source!=null)source.delete();}
        });
    }
    private void readStudyEvidence(File file,Quest q,int token,int gen,String hash){
        studyProofOk=false;final StudyReview.Check check=studyCheck;
        proofStatus.setText("Checking readable proof against your study topic…");updateProofButton();
        TextRecognizer recognizer=TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);
        try{
            recognizer.process(InputImage.fromFilePath(this,Uri.fromFile(file))).addOnSuccessListener(result->{
                if(token!=screenToken||gen!=evidenceGeneration||check!=studyCheck)return;
                StudyReview.Evidence verdict=StudyReview.verify(check,result.getText(),hash);studyProofOk=verdict.passed;
                proofStatus.setText(verdict.reason+(verdict.passed?" Confirm it is your work.":" Try a different image."));
                proofStatus.setTextColor(verdict.passed?DARK:RED);updateProofButton();
            }).addOnFailureListener(e->{if(token==screenToken&&gen==evidenceGeneration){studyProofOk=false;proofStatus.setText("Couldn't read study text. Choose a clearer photo.");proofStatus.setTextColor(RED);updateProofButton();}})
            .addOnCompleteListener(t->recognizer.close());
        }catch(Exception e){recognizer.close();studyProofOk=false;proofStatus.setText("Cannot read this image.");updateProofButton();}
    }
    private void readDistance(File file,Quest q,int token,int gen){
        proofStatus.setText("Reading distance on device…");
        TextRecognizer recognizer=TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);
        try{
            recognizer.process(InputImage.fromFilePath(this,Uri.fromFile(file))).addOnSuccessListener(result->{
              if(token!=screenToken||gen!=evidenceGeneration)return;
              runKm=DistanceParser.kilometers(result.getText());
              if(runKm>=q.goal)proofStatus.setText(String.format(Locale.US,"Distance read: %.2f km. Check it matches your run.",runKm));
              else if(runKm>0)proofStatus.setText(String.format(Locale.US,"Only %.2f km read; target is %d km.",runKm,q.goal));
              else proofStatus.setText("No distance found. Choose a clearer screenshot with km or mi.");
              updateProofButton();
            }).addOnFailureListener(e->{if(token==screenToken&&gen==evidenceGeneration){proofStatus.setText("Text could not be read. Try a clearer image.");updateProofButton();}})
            .addOnCompleteListener(t->recognizer.close());
        }catch(Exception e){recognizer.close();proofStatus.setText("Cannot read this screenshot.");updateProofButton();}
    }
    private void updateProofButton(){if(proofFinish==null)return;boolean ok=active!=null&&proofFile!=null&&!proofHash.isEmpty()&&attested&&(!active.quiz()||quizPassed&&studyCheck!=null&&studyProofOk)&&(!active.kind.equals("RUN")||runKm>=active.goal);proofFinish.setEnabled(ok);proofFinish.setAlpha(ok?1f:.45f);}
    private void finishEvidence(Quest q){
        if(proofFile==null||!attested||q.quiz()&&(!quizPassed||studyCheck==null||!studyProofOk)||q.kind.equals("RUN")&&runKm<q.goal||store.usedProof(proofHash)){toast("Complete all verification steps first.");return;}
        File dir=new File(getFilesDir(),"evidence");dir.mkdirs();
        File saved=new File(dir,UUID.randomUUID()+".img");
        try(InputStream in=new FileInputStream(proofFile);OutputStream out=new FileOutputStream(saved)){byte[] b=new byte[32768];int n;while((n=in.read(b))!=-1)out.write(b,0,n);}catch(IOException e){saved.delete();toast("Not enough storage to save proof.");return;}
        String mode=q.quiz()?"topic quiz + verified text evidence":q.kind.equals("RUN")?"screenshot + distance text":"photo (self-attested)";
        Quest record=q.quiz()?new Quest(q.id,q.title,q.kind,q.goal,q.xp,studyCheck.topic,"",""):q;
        award(record,mode,proofHash,saved);
    }
    private void award(Quest q,String mode,String hash,File file){
        int oldLevel=store.xp()/100+1;
        if(!store.complete(q,mode,hash,file==null?null:file.getName())){if(file!=null)file.delete();toast("Quest already completed or could not save.");show("Today");return;}
        clearEvidence();int level=store.xp()/100+1;
        base("Success",false);active=null;heading("Quest complete!","You showed up and earned it.");
        LinearLayout c=card(PALE);Sprout sprout=new Sprout(store.outfit());c.addView(sprout,new LinearLayout.LayoutParams(-1,dp(175)));TextView title=txt("+"+q.xp+" XP",44,DARK,true);title.setGravity(Gravity.CENTER);add(c,title);TextView m=txt(level>oldLevel?"Level up! You're now level "+level+" 🎉":q.title+" completed",18,INK,true);m.setGravity(Gravity.CENTER);add(c,m);space(c,8);add(c,txt("Saved to your private quest history.",14,MUTED,false));add(content,c);space(content,15);add(content,button("Back to today",GREEN,WHITE,()->show("Today")));space(content,7);add(content,button("See rewards",PALE,DARK,()->show("Rewards")));
    }
    private void clearEvidence(){evidenceGeneration++;if(proofFile!=null)proofFile.delete();proofFile=null;proofHash="";runKm=-1;studyProofOk=false;}
    private void removeOldCache(){for(String folder:new String[]{"proof","capture"}){File dir=new File(getCacheDir(),folder);File[] f=dir.listFiles();if(f!=null)for(File x:f)if(System.currentTimeMillis()-x.lastModified()>86400000L)x.delete();}}
    private void rewardsPage(){
        int lvl=store.xp()/100+1;heading("Little treasures","Level "+lvl+"  ·  Rewards are for fun, not a rule for rest.");
        LinearLayout hero=card(PALE);hero.addView(new Sprout(store.outfit()),new LinearLayout.LayoutParams(-1,dp(150)));add(hero,txt("Your Questling",20,DARK,true));add(hero,txt("Unlock accessories as you grow.",14,MUTED,false));add(content,hero);space(content,14);
        reward("sprout","🌱 Classic sprout","A friendly little hatchling.",1,lvl,false);reward("lantern","🏮 Lantern buddy","Carry a warm lantern into study time.",2,lvl,false);reward("crown","👑 Leaf crown","A tiny crown for your garden guardian.",4,lvl,false);reward("star","⭐ Star explorer","A sparkling adventure outfit.",6,lvl,false);
        space(content,6);add(content,txt("Achievement badges",20,INK,true));space(content,8);
        LinearLayout badges=card(LAV);add(badges,txt((store.history().length()>0?"🏅":"🔒")+" First step  ·  Complete one quest",14,INK,true));space(badges,7);
        add(badges,txt((store.activeDays()>=3?"🏅":"🔒")+" Steady gardener  ·  3 active days",14,INK,true));space(badges,7);
        add(badges,txt((store.history().length()>=10?"🏅":"🔒")+" Adventurer  ·  10 finished quests",14,INK,true));add(content,badges);space(content,15);
        add(content,txt("Personal reward vouchers",20,INK,true));space(content,8);
        reward("game","🎮 Game break","Enjoy a guilt-free gaming session.",3,lvl,true);reward("anime","🍿 Anime night","Pick an episode and a cozy break.",5,lvl,true);reward("snack","🍪 Favorite snack","Treat yourself if you want.",8,lvl,true);
        add(content,txt("You never need to earn permission to eat, sleep, or take care of yourself.",12,MUTED,false));
    }
    private void reward(String id,String title,String desc,int req,int level,boolean voucher){
        boolean unlocked=level>=req;
        LinearLayout c=card(unlocked?WHITE:0xffeeeee5);add(c,txt(title,18,INK,true));space(c,4);add(c,txt(desc,13,MUTED,false));space(c,8);
        boolean equipped=id.equals(store.outfit()),redeemed=store.redeemed(id);
        Button b=button(!unlocked?"🔒 Level "+req:voucher?(redeemed?"Claimed":"Claim voucher"):(equipped?"Equipped":"Equip"),unlocked?GREEN:0xffd8ded0,unlocked?WHITE:MUTED,()->{if(voucher){store.redeem(id);toast("Enjoy your treat!");}else store.equip(id);show("Rewards");});
        b.setEnabled(unlocked&&!(voucher?redeemed:equipped));add(c,b);add(content,c);space(content,9);
    }
    private void historyPage(){
        heading("Your adventure",store.xp()+" XP earned across "+store.activeDays()+" active days.");
        JSONArray list=store.history();
        if(list.length()==0){LinearLayout c=card(PALE);add(c,txt("Your story starts with one quest.",19,DARK,true));add(c,txt("Completed quests will appear here.",13,MUTED,false));add(content,c);}
        for(int i=list.length()-1;i>=0;i--){JSONObject o=list.optJSONObject(i);if(o==null)continue;LinearLayout c=card(WHITE);add(c,txt("✓ "+o.optString("title")+"   +"+o.optInt("xp")+" XP",17,INK,true));space(c,3);add(c,txt(o.optString("day")+"  ·  "+o.optString("mode")+(o.optString("topic").isEmpty()?"":"  ·  "+o.optString("topic")),12,MUTED,false));File f=new File(new File(getFilesDir(),"evidence"),o.optString("file","missing"));if(f.isFile()){space(c,8);add(c,button("View private proof",PALE,DARK,()->viewEvidence(f)));}add(content,c);space(content,8);}
        space(content,8);add(content,txt("Privacy",20,INK,true));space(content,5);add(content,txt("Camera frames are transient; proof pictures are stored privately on the device. On-device OCR checks study proof. Only when you choose an online question are your topic and study-source text sent to Groq. You may delete pictures without losing earned XP.",13,MUTED,false));space(content,8);
        add(content,button("Change display name",PALE,DARK,()->showNameDialog(false)));space(content,8);
        add(content,button("Delete saved proof photos",PALE,DARK,()->new AlertDialog.Builder(this).setTitle("Delete evidence photos?").setMessage("XP, quest history and duplicate checks remain. Only saved pictures are removed.").setNegativeButton("Cancel",null).setPositiveButton("Delete",(d,w)->{File[] fs=new File(getFilesDir(),"evidence").listFiles();if(fs!=null)for(File f:fs)f.delete();show("History");}).show()));
    }
    private void viewEvidence(File f){BitmapFactory.Options b=new BitmapFactory.Options();b.inJustDecodeBounds=true;BitmapFactory.decodeFile(f.getPath(),b);b.inJustDecodeBounds=false;b.inSampleSize=Math.max(1,Math.max(b.outWidth,b.outHeight)/1000);Bitmap bitmap=BitmapFactory.decodeFile(f.getPath(),b);if(bitmap==null){toast("Photo unavailable.");return;}ImageView im=new ImageView(this);im.setImageBitmap(bitmap);im.setAdjustViewBounds(true);new AlertDialog.Builder(this).setTitle("Private evidence").setView(im).setPositiveButton("Close",null).show();}
    @Override protected void onDestroy(){stopCamera();stopFocus();clearEvidence();cameraExecutor.shutdown();io.shutdown();aiExecutor.shutdownNow();super.onDestroy();}
    private final class WelcomeFace extends View{
        final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        WelcomeFace(){super(MainActivity.this);setContentDescription("Happy cartoon Questling face");}
        void color(int c){p.setColor(c);p.setStyle(Paint.Style.FILL);}
        @Override protected void onDraw(Canvas c){
            super.onDraw(c);float sc=Math.min(getWidth(),getHeight())/100f;c.save();c.translate((getWidth()-100*sc)/2,(getHeight()-100*sc)/2);c.scale(sc,sc);
            int exp=WelcomeQuotes.expression(quoteIndex);
            color(0xff438b60);Path leaf=new Path();leaf.moveTo(50,30);leaf.cubicTo(28,29,18,4,32,4);leaf.cubicTo(43,5,51,13,51,23);leaf.cubicTo(57,8,69,0,80,8);leaf.cubicTo(83,20,66,29,54,31);leaf.close();c.drawPath(leaf,p);
            color(0xff82c57c);c.drawRoundRect(5,23,95,94,32,32,p);color(0xffa8db9b);c.drawOval(20,33,80,72,p);
            color(0xfff1a597);c.drawOval(14,64,28,73,p);c.drawOval(72,64,86,73,p);
            color(INK);
            if(exp==1||exp==4){p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(3.4f);p.setStrokeCap(Paint.Cap.ROUND);c.drawArc(25,50,40,63,190,160,false,p);c.drawArc(60,50,75,63,190,160,false,p);p.setStyle(Paint.Style.FILL);}
            else if(exp==2){c.drawOval(28,49,39,63,p);p.setStrokeWidth(3.1f);p.setStyle(Paint.Style.STROKE);c.drawArc(60,51,75,62,190,160,false,p);p.setStyle(Paint.Style.FILL);}
            else{c.drawOval(28,49,39,63,p);c.drawOval(61,49,72,63,p);color(WHITE);c.drawCircle(32,52,2,p);c.drawCircle(65,52,2,p);color(INK);}
            if(exp==3){c.drawOval(45,67,55,77,p);}
            else if(exp==5){c.drawRoundRect(42,65,58,75,5,5,p);color(0xfff6b9b0);c.drawOval(47,69,56,74,p);}
            else{color(INK);p.setStrokeWidth(2.7f);p.setStrokeCap(Paint.Cap.ROUND);p.setStyle(Paint.Style.STROKE);c.drawArc(40,63,60,78,10,160,false,p);p.setStyle(Paint.Style.FILL);}
            if(exp==4||exp==5){color(0xffe6af39);c.drawCircle(89,27,3.5f,p);c.drawCircle(93,16,2.4f,p);}
            c.restore();
        }
    }
    private final class Sprout extends View{
        final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);final String outfit;
        Sprout(String o){super(MainActivity.this);outfit=o;setContentDescription("Cute sprout mascot in "+o+" outfit");}
        void color(int c){p.setColor(c);p.setStyle(Paint.Style.FILL);}
        @Override protected void onDraw(Canvas c){
            super.onDraw(c);float scale=Math.min(getWidth()/120f,getHeight()/128f);c.save();c.translate((getWidth()-120*scale)/2,(getHeight()-128*scale)/2);c.scale(scale,scale);
            color(0xffc7dac0);c.drawOval(13,105,107,119,p);
            color(0xff559a68);Path stem=new Path();stem.moveTo(59,36);stem.cubicTo(24,37,21,8,30,8);stem.cubicTo(54,9,58,19,60,31);stem.cubicTo(64,13,82,5,95,13);stem.cubicTo(95,30,78,39,64,40);stem.close();c.drawPath(stem,p);
            color(0xff8ac87e);c.drawRoundRect(13,35,107,109,37,37,p);color(0xffacdca0);c.drawOval(29,45,81,83,p);
            color(INK);c.drawOval(33,63,43,76,p);c.drawOval(77,63,87,76,p);p.setStrokeWidth(2.7f);p.setStyle(Paint.Style.STROKE);c.drawArc(51,73,69,86,5,170,false,p);p.setStyle(Paint.Style.FILL);
            color(0xfff0ac9e);c.drawOval(24,77,37,84,p);c.drawOval(84,77,97,84,p);
            if(outfit.equals("lantern")){color(0xff9d6128);c.drawRoundRect(88,82,108,109,5,5,p);color(0xffffd86e);c.drawRoundRect(91,86,105,104,3,3,p);color(0xff9d6128);c.drawRect(93,78,103,83,p);}
            if(outfit.equals("crown")){color(GOLD);Path crown=new Path();crown.moveTo(33,33);crown.lineTo(28,16);crown.lineTo(47,24);crown.lineTo(60,8);crown.lineTo(72,24);crown.lineTo(92,16);crown.lineTo(88,33);crown.close();c.drawPath(crown,p);}
            if(outfit.equals("star")){color(GOLD);Path star=new Path();for(int i=0;i<10;i++){double a=Math.PI*i/5-Math.PI/2;float r=i%2==0?17:7;float x=94+(float)Math.cos(a)*r,y=28+(float)Math.sin(a)*r;if(i==0)star.moveTo(x,y);else star.lineTo(x,y);}star.close();c.drawPath(star,p);}
            c.restore();
        }
    }
}
