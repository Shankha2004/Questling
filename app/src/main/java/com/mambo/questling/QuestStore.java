package com.mambo.questling;
import android.content.Context;
import android.content.SharedPreferences;
import org.json.*;
import java.time.LocalDate;
import java.util.*;

final class QuestStore {
    private final SharedPreferences prefs;
    QuestStore(Context ctx){prefs=ctx.getSharedPreferences("questling",Context.MODE_PRIVATE);}
    private JSONArray array(String key){try{return new JSONArray(prefs.getString(key,"[]"));}catch(Exception e){return new JSONArray();}}
    List<Quest> quests(){
        if(!prefs.contains("quests")){
            List<Quest> seeds=Arrays.asList(
              new Quest("push","Push-ups","PUSHUP",5,40,"","",""),
              new Quest("squat","Squats","SQUAT",10,40,"","",""),
              new Quest("plank","Plank hold","PLANK",20,30,"","",""),
              new Quest("jack","Jumping jacks","JACK",10,30,"","",""),
              new Quest("dsa","DSA practice","CODE",1,50,"DSA","",""),
              new Quest("python","Learn Python","STUDY",1,40,"Python","",""),
              new Quest("dbms","Revise DBMS","STUDY",1,40,"DBMS","",""),
              new Quest("run","Go for a run","RUN",2,50,"","",""),
              new Quest("desk","Tidy your study space","PHOTO",1,20,"","",""));
            saveQuests(seeds);return new ArrayList<>(seeds);
        }
        ArrayList<Quest> list=new ArrayList<>();JSONArray a=array("quests");
        for(int i=0;i<a.length();i++){JSONObject o=a.optJSONObject(i);if(o!=null)list.add(Quest.from(o));}return list;
    }
    boolean saveQuests(List<Quest> q){try{JSONArray a=new JSONArray();for(Quest row:q)a.put(row.json());return prefs.edit().putString("quests",a.toString()).commit();}catch(JSONException e){return false;}}
    JSONArray history(){return array("history");}
    String today(){return LocalDate.now().toString();}
    boolean completed(String id){
        JSONArray a=history();
        for(int i=0;i<a.length();i++){JSONObject o=a.optJSONObject(i);if(o!=null&&id.equals(o.optString("id"))&&today().equals(o.optString("day")))return true;}return false;
    }
    boolean oldStudyCompleteToday(String id){
        JSONArray a=history();for(int i=0;i<a.length();i++){JSONObject o=a.optJSONObject(i);if(o!=null&&id.equals(o.optString("id"))&&today().equals(o.optString("day"))&&"quiz + photo".equals(o.optString("mode")))return true;}return false;
    }
    synchronized String undoOldStudyToday(String id){
        JSONArray a=history();for(int i=0;i<a.length();i++){JSONObject o=a.optJSONObject(i);if(o!=null&&id.equals(o.optString("id"))&&today().equals(o.optString("day"))&&"quiz + photo".equals(o.optString("mode"))){
            String file=o.optString("file","");a.remove(i);return prefs.edit().putString("history",a.toString()).commit()?file:null;
        }}return null;
    }
    boolean usedProof(String hash){
        if(hash==null||hash.isEmpty())return false;
        JSONArray a=history();for(int i=0;i<a.length();i++){JSONObject o=a.optJSONObject(i);if(o!=null&&hash.equals(o.optString("hash")))return true;}return false;
    }
    synchronized boolean complete(Quest q,String mode,String hash,String file){
        if(completed(q.id)||usedProof(hash))return false;
        boolean camera=q.workout()&&"live camera".equals(mode);
        boolean study=q.quiz()&&"topic quiz + verified text evidence".equals(mode);
        boolean run=q.kind.equals("RUN")&&"screenshot + distance text".equals(mode);
        boolean photo=q.kind.equals("PHOTO")&&"photo (self-attested)".equals(mode);
        if(!camera&&!study&&!run&&!photo)return false;
        if(!camera&&(hash==null||hash.isEmpty()||file==null||file.isEmpty()))return false;
        try{JSONArray a=history();a.put(new JSONObject().put("id",q.id).put("title",q.title).put("day",today()).put("xp",q.xp).put("mode",mode).put("topic",q.quiz()?q.topic:"").put("hash",hash==null?"":hash).put("file",file==null?"":file));
        return prefs.edit().putString("history",a.toString()).commit();}catch(JSONException e){return false;}
    }
    int xp(){int x=0;JSONArray a=history();for(int i=0;i<a.length();i++){JSONObject o=a.optJSONObject(i);if(o!=null)x+=Math.max(0,o.optInt("xp"));}return x;}
    int todayCount(){int x=0;JSONArray a=history();for(int i=0;i<a.length();i++){JSONObject o=a.optJSONObject(i);if(o!=null&&today().equals(o.optString("day")))x++;}return x;}
    int activeDays(){Set<String>s=new HashSet<>();JSONArray a=history();for(int i=0;i<a.length();i++){JSONObject o=a.optJSONObject(i);if(o!=null)s.add(o.optString("day"));}return s.size();}
    boolean hasDisplayName(){return prefs.contains("display_name");}
    String displayName(){return prefs.getString("display_name","adventurer");}
    boolean setDisplayName(String value){
        String name=value==null?"":value.trim().replaceAll("[\\p{Cntrl}]","").replaceAll("\\s+"," ");
        if(name.length()>40)return false;
        if(name.isEmpty())name="adventurer";
        return prefs.edit().putString("display_name",name).commit();
    }
    void equip(String id){prefs.edit().putString("outfit",id).apply();}
    String outfit(){return prefs.getString("outfit","sprout");}
    int nextWelcome(){int i=WelcomeQuotes.next(prefs.getInt("welcomeIndex",-1));prefs.edit().putInt("welcomeIndex",i).commit();return i;}
    boolean redeemed(String id){return prefs.getBoolean("reward_"+id,false);}
    void redeem(String id){prefs.edit().putBoolean("reward_"+id,true).apply();}
}
