package com.mambo.questling;

/** Dependency-free workout state machine. Input is upright, rotation-corrected
 *  pixel coordinates with confidence; 2D approximations, not medical advice. */
public final class PoseEngine {
    public enum Kind { PUSHUP, SQUAT, PLANK, JACK }
    public static final class P {
        public final double x,y,c;
        public P(double x,double y,double c){this.x=x;this.y=y;this.c=c;}
    }
    public static final class Frame {
        public final P[] p;
        public final int width,height;
        public Frame(P[] p){this(p,640,480);}
        public Frame(P[] p,int width,int height){this.p=p;this.width=width;this.height=height;}
        public P at(int i){return p!=null && i<p.length ? p[i] : null;}
    }
    public static final class Result {
        public final int count;
        public final boolean valid,done;
        public final String message;
        Result(int c,boolean v,boolean d,String m){count=c;valid=v;done=d;message=m;}
    }
    private final Kind kind;
    private final int goal;
    private int count=0, phase=0, candidate=0, stable=0;
    private long last=-1, phaseAt=-1, hold=0, validSince=-1;
    private int trackedSide=-1;
    private double startX=Double.NaN,startY=Double.NaN,startWidth=Double.NaN;
    private double calibrationX,calibrationY,calibrationWidth;
    private int calibrationFrames;
    private long calibrationAt=-1;
    private double pushDepth=Double.NaN;
    private boolean pushTransition;
    private boolean jackArmsOnly;
    public double guideDepth(){return pushDepth;}
    public boolean jackArmsOnly(){return jackArmsOnly;}
    public void setJackArmsOnly(boolean enabled){
        if(kind!=Kind.JACK||jackArmsOnly==enabled)return;
        interrupt();jackArmsOnly=enabled;
    }
    private long plankLastGood=-1;
    private boolean plankMissed=false;
    private long jackMissedAt=-1, jackFeetMissedAt=-1;
    private boolean jackFeetRequired=false;
    private double jackClosedFeet=Double.NaN;
    public boolean jackChecksFeet(){return jackFeetRequired;}
    public boolean calibrated(){return Double.isFinite(startY);}
    public double guideX(){return startX;}
    public double guideY(){return startY;}
    public double guideWidth(){return startWidth;}
    public void recalibrate(){interrupt();startX=startY=startWidth=Double.NaN;calibrationFrames=0;calibrationAt=-1;pushDepth=Double.NaN;}
    public PoseEngine(Kind k,int goal){this.kind=k;this.goal=Math.max(1,goal);}
    public int getCount(){return count;}
    public void interrupt(){pushTransition=false;calibrationFrames=0;calibrationAt=-1;phase=0;candidate=0;stable=0;last=-1;phaseAt=-1;hold=0;validSince=-1;trackedSide=-1;plankLastGood=-1;plankMissed=false;jackMissedAt=jackFeetMissedAt=-1;jackFeetRequired=false;jackClosedFeet=Double.NaN;if(kind==Kind.PLANK&&count<goal)count=0;}
    private Result result(boolean valid,String msg){return new Result(count,valid,count>=goal,msg);}
    private boolean ok(P p){return p!=null&&p.c>=.65&&Double.isFinite(p.x)&&Double.isFinite(p.y);}
    private boolean all(P... ps){for(P p:ps)if(!ok(p))return false;return true;}
    static double dist(P a,P b){return Math.hypot(a.x-b.x,a.y-b.y);}
    static double angle(P a,P b,P c){
        double u=Math.hypot(a.x-b.x,a.y-b.y),v=Math.hypot(c.x-b.x,c.y-b.y);
        if(u<1||v<1)return 0;
        double dot=((a.x-b.x)*(c.x-b.x)+(a.y-b.y)*(c.y-b.y))/(u*v);
        return Math.toDegrees(Math.acos(Math.max(-1,Math.min(1,dot))));
    }
    private int side(Frame f,boolean arms){
        double best=-1;int s=-1;
        for(int i=0;i<2;i++){
            P a=f.at(11+i), b=f.at(23+i), c=f.at(25+i), d=f.at(27+i), e=f.at(13+i),w=f.at(15+i);
            if(!all(a,b,c,d)||arms&&!all(e,w))continue;
            double conf=Math.min(Math.min(a.c,b.c),Math.min(c.c,d.c));
            if(arms)conf=Math.min(conf,Math.min(e.c,w.c));
            if(conf>best){best=conf;s=i;}
        }
        return s;
    }
    private Result invalid(String reason){
        if(kind==Kind.PLANK){hold=0;count=0;validSince=-1;}
        pushTransition=false;phase=0;candidate=0;stable=0;phaseAt=-1;trackedSide=-1;
        return result(false,reason);
    }
    static boolean confident(P p,double threshold,Frame f){
        return p!=null&&p.c>=threshold&&Double.isFinite(p.x)&&Double.isFinite(p.y)&&p.x>=0&&p.x<=f.width&&p.y>=0&&p.y<=f.height;
    }
    private Result plankMiss(long now,String msg){
        calibrationFrames=0;
        plankMissed=true;
        if(plankLastGood<0||now-plankLastGood>450){hold=0;count=0;plankLastGood=-1;}
        return result(false,msg);
    }
    private Result updateFrontPlank(Frame f,long now){
        if(f==null)return plankMiss(now,"Keep both shoulders visible.");
        P l=f.at(11),r=f.at(12);
        if(!confident(l,.50,f)||!confident(r,.50,f))return plankMiss(now,"Show both shoulders to the camera.");
        double midX=(l.x+r.x)/2,midY=(l.y+r.y)/2,sw=Math.abs(r.x-l.x);
        if(sw<f.width*.12||sw>f.width*.90||midX<f.width*.15||midX>f.width*.85||midY<f.height*.08||midY>f.height*.94||Math.abs(l.y-r.y)>sw*.23)
            return plankMiss(now,"Face the camera and level your shoulders.");
        if(!calibrated()){
            if(calibrationFrames==0||Math.abs(midY-calibrationY)>sw*.10||Math.abs(midX-calibrationX)>sw*.10||Math.abs(sw-calibrationWidth)>sw*.15){
                calibrationFrames=1;calibrationX=midX;calibrationY=midY;calibrationWidth=sw;
                return result(false,"Get into your plank and hold still to set the guide.");
            }
            if(++calibrationFrames<3)return result(false,"Hold still…");
            startX=calibrationX;startY=calibrationY;startWidth=calibrationWidth;
        }
        if(Math.abs(midX-startX)>startWidth*.23||Math.abs(midY-startY)>startWidth*.18||sw<startWidth*.70||sw>startWidth*1.40)
            return plankMiss(now,"Return your shoulders to the green guide.");
        if(plankLastGood>=0&&!plankMissed)hold+=Math.min(500,Math.max(0,now-plankLastGood));
        else if(plankLastGood>=0&&now-plankLastGood>450)hold=0;
        plankLastGood=now;plankMissed=false;
        count=(int)Math.min(goal,hold/1000);
        return result(true,count>=goal?"Quest complete!":"Nice! Hold your shoulder position.");
    }
    static final double PUSH_CONFIDENCE=.33, JACK_SHOULDER_CONFIDENCE=.35, JACK_HAND_CONFIDENCE=.32, JACK_FOOT_CONFIDENCE=.40;

    private Result pushMiss(long now,String message){
        // A brief missed landmark must not restart the entire calibration,
        // but an unfinished rep is never credited across a missing pose.
        if(!calibrated()&&(calibrationAt<0||now-calibrationAt>850)){
            calibrationFrames=0;calibrationAt=-1;
        }
        return invalid(message);
    }
    private Result updatePush(Frame f,long now){
        if(f==null)return pushMiss(now,"Show both shoulders to the camera.");
        P l=f.at(11),r=f.at(12);
        if(!confident(l,PUSH_CONFIDENCE,f)||!confident(r,PUSH_CONFIDENCE,f))
            return pushMiss(now,"Show both shoulders to the camera.");
        double midX=(l.x+r.x)/2,midY=(l.y+r.y)/2,sw=Math.abs(r.x-l.x);
        if(sw<Math.max(16,f.width*.08)||sw>f.width*.96||Math.abs(l.y-r.y)>sw*.32)
            return pushMiss(now,"Face the camera and keep both shoulders fairly level.");
        if(!calibrated()){
            // A floor-level camera often places the shoulders low in the
            // image. Measure available space rather than demand a fixed band.
            double room=f.height-Math.max(l.y,r.y)-2;
            if(room<sw*.25){
                calibrationFrames=0;calibrationAt=-1;
                return invalid("Tilt the phone down a little so both shoulders can move lower.");
            }
            if(calibrationFrames==0||Math.abs(midY-calibrationY)>sw*.13||
                Math.abs(midX-calibrationX)>sw*.13||Math.abs(sw-calibrationWidth)>sw*.23){
                calibrationFrames=1;calibrationX=midX;calibrationY=midY;calibrationWidth=sw;
                calibrationAt=now;
                return result(false,"Straighten your arms. Hold still to set the top line (1/3).");
            }
            calibrationAt=now;
            calibrationX=(calibrationX+midX)/2;calibrationY=(calibrationY+midY)/2;
            calibrationWidth=(calibrationWidth+sw)/2;
            if(++calibrationFrames<3)return result(false,"Hold your starting position (2/3).");
            startX=calibrationX;startY=calibrationY;startWidth=calibrationWidth;
            // Keep a meaningful measured movement even near the bottom edge.
            pushDepth=Math.max(startWidth*.18,Math.min(startWidth*.24,room*.72));
            phase=1;phaseAt=now;candidate=stable=0;pushTransition=false;
            return result(true,"Calibrated! Lower to the bottom line.");
        }
        if(Math.abs(midX-startX)>startWidth*.33||sw<startWidth*.60||sw>startWidth*1.65||midY<startY-startWidth*.28)
            return pushMiss(now,"Return to your shoulder guide, or tap Recalibrate if the phone moved.");
        double drop=midY-startY;
        int state=drop<=startWidth*.09?1:drop>=pushDepth?2:3;
        if(phase!=0&&now-phaseAt>12000){phase=0;candidate=stable=0;pushTransition=false;}
        if(state==3){
            candidate=stable=0;
            if(phase==1||phase==2)pushTransition=true;
            return result(true,phase==2?"Return to the top line.":phase==1?"Lower to the bottom line.":"Start at the top line.");
        }
        if(state!=candidate){candidate=state;stable=1;}else stable++;
        // At slower inference rates a transition plus one endpoint is enough.
        // A single isolated endpoint with no observed approach is not.
        if(stable<2&&!pushTransition)return result(true,"Hold that position a moment.");
        if(state==1&&phase==0){phase=1;phaseAt=now;pushTransition=false;}
        else if(state==2&&phase==1&&now-phaseAt>=150){phase=2;phaseAt=now;pushTransition=false;}
        else if(state==1&&phase==2&&now-phaseAt>=150){count++;phase=1;phaseAt=now;pushTransition=false;}
        else if((state==1&&phase==1)||(state==2&&phase==2))pushTransition=false;
        return result(true,count>=goal?"Quest complete!":phase==2?"Great! Return to the top line.":phase==1?"Lower to the bottom line.":"Start at the top line.");
    }

    static P jackHand(Frame f,int side){
        P wrist=f.at(15+side);
        if(confident(wrist,JACK_HAND_CONFIDENCE,f))return wrist;
        // Motion blur may hide a wrist briefly while a hand landmark remains.
        P best=null;
        for(int index:new int[]{17+side,19+side,21+side}){
            P hand=f.at(index);
            if(confident(hand,JACK_HAND_CONFIDENCE,f)&&(best==null||hand.c>best.c))best=hand;
        }
        return best;
    }
    static double jackHighLine(Frame f){
        P ls=f.at(11),rs=f.at(12),nose=f.at(0);
        double sw=Math.abs(ls.x-rs.x);
        double high=(ls.y+rs.y)/2-sw*.35;
        return confident(nose,.40,f)?Math.min(high,nose.y+sw*.20):high;
    }
    private Result jackMiss(long now,String msg){
        if(jackMissedAt<0)jackMissedAt=now;
        if(now-jackMissedAt>400){phase=0;phaseAt=-1;jackFeetRequired=false;jackClosedFeet=Double.NaN;}
        return result(false,msg);
    }
    private Result updateJack(Frame f,long now){
        if(f==null)return jackMiss(now,"Face the camera; show shoulders and both hands.");
        P ls=f.at(11),rs=f.at(12),lw=jackHand(f,0),rw=jackHand(f,1),la=f.at(27),ra=f.at(28);
        if(!confident(ls,JACK_SHOULDER_CONFIDENCE,f)||!confident(rs,JACK_SHOULDER_CONFIDENCE,f)||lw==null||rw==null)
            return jackMiss(now,"Keep both shoulders and hands in view, including overhead.");
        double sw=Math.abs(ls.x-rs.x);
        if(sw<Math.max(10,f.width*.055)||Math.abs(ls.y-rs.y)>sw*.65)
            return jackMiss(now,"Face the camera, with both shoulders visible.");
        double highLine=jackHighLine(f);
        boolean low=lw.y>ls.y+sw*.18&&rw.y>rs.y+sw*.18;
        boolean high=lw.y<=highLine&&rw.y<=highLine;
        boolean feetVisible=!jackArmsOnly&&confident(la,JACK_FOOT_CONFIDENCE,f)&&confident(ra,JACK_FOOT_CONFIDENCE,f);
        double feet=feetVisible?Math.abs(la.x-ra.x)/sw:Double.NaN;
        boolean feetClosed=feetVisible&&feet<=1.45;
        if(jackMissedAt>=0&&now-jackMissedAt>400){phase=0;phaseAt=-1;jackFeetRequired=false;jackClosedFeet=Double.NaN;}
        jackMissedAt=-1;
        if(phase!=0&&now-phaseAt>7000){phase=0;phaseAt=-1;jackFeetRequired=false;jackClosedFeet=Double.NaN;}
        if(phase==0){
            if(low&&(!feetVisible||feetClosed)){
                phase=1;phaseAt=now;jackFeetMissedAt=-1;jackFeetRequired=feetVisible;jackClosedFeet=feet;
                return result(true,jackFeetRequired?"Ready! Raise both hands overhead and spread feet.":"Arms-only estimate: raise both hands overhead.");
            }
            return result(true,"Start with both hands down and feet together.");
        }
        String mode=jackFeetRequired?"":" (arms only)";
        if(jackFeetRequired&&!feetVisible){
            if(jackFeetMissedAt<0)jackFeetMissedAt=now;
            if(now-jackFeetMissedAt>500){
                phase=0;phaseAt=-1;jackFeetRequired=false;jackClosedFeet=Double.NaN;
            }
            // Feet must be measured at both endpoints; transient blur between
            // endpoints is not itself a reason to discard an otherwise valid rep.
            return result(false,"Show both feet at each endpoint, or choose arms-only mode.");
        }
        if(jackFeetMissedAt>=0&&now-jackFeetMissedAt>500){
            phase=0;phaseAt=-1;jackFeetRequired=false;jackClosedFeet=Double.NaN;jackFeetMissedAt=-1;
            return result(false,"Tracking lost. Start again with both hands down.");
        }
        jackFeetMissedAt=-1;
        if(phase==1){
            boolean spread=!jackFeetRequired||(feet>=.95&&feet>=jackClosedFeet+.25);
            if(high&&spread&&now-phaseAt>=90){phase=2;phaseAt=now;return result(true,"Great! Arms down, feet together."+mode);}
            if(high&&!spread)return result(true,"Spread your feet a little wider.");
            return result(true,"Raise both hands overhead."+mode);
        }
        boolean returned=!jackFeetRequired||(feetClosed&&feet<=jackClosedFeet+.24);
        if(low&&returned&&now-phaseAt>=90){
            count++;phase=1;phaseAt=now;jackFeetMissedAt=-1;jackFeetRequired=feetVisible;jackClosedFeet=feet;
            return result(true,count>=goal?"Quest complete!":"Nice! Next rep."+mode);
        }
        return result(true,"Bring both hands down and feet together."+mode);
    }

    /** Monotonic timestamps in ms. No missing-time credit or phase bridging. */
    public Result update(Frame f,long now){
        if(count>=goal)return result(true,"Quest complete!");
        if(last>=0 && (now<=last || now-last>((kind==Kind.PUSHUP||kind==Kind.JACK)?1250:650))){interrupt();calibrationFrames=0;}
        last=now;
        if(kind==Kind.PLANK)return updateFrontPlank(f,now);
        if(kind==Kind.JACK)return updateJack(f,now);
        if(kind==Kind.PUSHUP)return updatePush(f,now);
        if(f==null)return invalid("Step back until the required joints are visible.");
        int state=0; // 1=start, 2=bottom/open, 3=valid transition
        {
            boolean arms=kind!=Kind.SQUAT;
            int s=trackedSide>=0?trackedSide:side(f,arms);
            if(s<0)return invalid("Show your entire body from the side.");
            P sh=f.at(11+s),hip=f.at(23+s),knee=f.at(25+s),ankle=f.at(27+s),el=f.at(13+s),wr=f.at(15+s);
            if(!all(sh,hip,knee,ankle)||arms&&!all(el,wr))return invalid("Keep all body landmarks visible.");
            double torso=dist(sh,hip), leg=dist(hip,ankle);
            if(torso<25||leg<35)return invalid("Move closer so your posture is measurable.");
            double hipAngle=angle(sh,hip,ankle), kneeAngle=angle(hip,knee,ankle);
            if(kind==Kind.SQUAT){
                double vertical=Math.abs(hip.y-ankle.y);
                boolean upper=kneeAngle>=155&&hipAngle>=150&&sh.y<hip.y&&hip.y<ankle.y&&vertical>leg*.75;
                double flex=angle(sh,hip,knee);
                boolean lower=kneeAngle<=112&&flex<=125&&sh.y<hip.y&&hip.y<ankle.y&&Math.abs(hip.y-knee.y)<torso*.65;
                if(upper)state=1;else if(lower)state=2;else if(sh.y<hip.y&&hip.y<ankle.y&&kneeAngle>65)state=3;else return invalid("Stand side-on, then lower into a squat.");
            }else{
                boolean flat=Math.abs(sh.x-ankle.x)>Math.abs(sh.y-ankle.y)*1.45;
                if(!flat||hipAngle<155||kneeAngle<150)return invalid("Keep shoulders, hips and ankles in one straight line.");
                double elbow=angle(sh,el,wr);
                boolean support=wr.y>sh.y+torso*.12&&Math.abs(wr.x-sh.x)<torso*.8;
                if(!support)return invalid("Place your hands below your shoulders; side view.");
                if(elbow>=155)state=1;else if(elbow<=100&&elbow>=45)state=2;else if(elbow>100&&elbow<155)state=3;else return invalid("Use a controlled bend.");
            }
            if(phase!=0||state==1)trackedSide=s;
        }
        // Require at least two observations for each end position. Invalid input
        // resets the unfinished rep, not already completed reps.
        if(state==3){candidate=0;stable=0;return result(true,phase==2?"Return to the starting position.":phase==1?"Continue the movement.":"Start in the ready position.");}
        if(state!=candidate){candidate=state;stable=1;}else stable++;
        if(stable<2)return result(true,"Hold that position a moment.");
        if(phase==0&&state==1){phase=1;phaseAt=now;}
        else if(phase==1&&state==2&&now-phaseAt>=180){phase=2;phaseAt=now;}
        else if(phase==2&&state==1&&now-phaseAt>=180){count++;phase=1;phaseAt=now;}
        return result(true,count>=goal?"Quest complete!":phase==2?"Great! Return to start.":phase==1?(kind==Kind.PUSHUP?"Lower to the bottom line.":"Ready! Complete the full movement."):"Start in the ready position.");
    }
}
