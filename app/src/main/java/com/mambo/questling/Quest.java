package com.mambo.questling;

import org.json.JSONObject;
import org.json.JSONException;

final class Quest {
    final String id, title, kind, topic, prompt, answer;
    final int goal,xp;
    Quest(String id,String title,String kind,int goal,int xp,String topic,String prompt,String answer){
        this.id=id;this.title=title;this.kind=kind;this.goal=goal;this.xp=xp;this.topic=topic;this.prompt=prompt;this.answer=answer;
    }
    boolean workout(){return kind.equals("PUSHUP")||kind.equals("SQUAT")||kind.equals("PLANK")||kind.equals("JACK");}
    boolean quiz(){return kind.equals("STUDY")||kind.equals("CODE");}
    String icon(){switch(kind){case "PUSHUP":return "💪";case "SQUAT":return "🏋";case "PLANK":return "🛡";case "JACK":return "⚡";case "RUN":return "👟";case "STUDY":return "📚";case "CODE":return "💻";default:return "📷";}}
    String detail(){
        if(workout())return goal+(kind.equals("PLANK")?" seconds":" reps")+" • Live camera";
        if(quiz())return "Choose topic • Quiz + relevant proof";
        if(kind.equals("RUN"))return goal+" km • Screenshot";
        return "Photo proof • Self-attested";
    }
    JSONObject json() throws JSONException {
        return new JSONObject().put("id",id).put("title",title).put("kind",kind).put("goal",goal).put("xp",xp).put("topic",topic).put("prompt",prompt).put("answer",answer);
    }
    static Quest from(JSONObject o){return new Quest(o.optString("id"),o.optString("title"),o.optString("kind"),o.optInt("goal",1),o.optInt("xp",30),o.optString("topic"),o.optString("prompt"),o.optString("answer"));}
}
