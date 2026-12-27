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
    private long plankLastGood=-1;
    private boolean plankMissed=false;
    private long jackMissedAt=-1;
    private boolean jackFeetRequired=false;
    private double jackClosedFeet=Double.NaN;
    public boolean jackChecksFeet(){return jackFeetRequired;}
    public boolean calibrated(){return Double.isFinite(startY);}
    public double guideX(){return startX;}
    public double guideY(){return startY;}
    public double guideWidth(){return startWidth;}
    public void recalibrate(){interrupt();startX=startY=startWidth=Double.NaN;calibrationFrames=0;}
    public PoseEngine(Kind k,int goal){this.kind=k;this.goal=Math.max(1,goal);}
    public int getCount(){return count;}
    public void interrupt(){phase=0;candidate=0;stable=0;last=-1;phaseAt=-1;hold=0;validSince=-1;trackedSide=-1;plankLastGood=-1;plankMissed=false;jackMissedAt=-1;jackFeetRequired=false;jackClosedFeet=Double.NaN;if(kind==Kind.PLANK&&count<goal)count=0;}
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
        phase=0;candidate=0;stable=0;phaseAt=-1;trackedSide=-1;
        return result(false,reason);
    }
    private boolean confident(P p,double threshold,Frame f){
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
    private Result jackMiss(long now,String msg){
        if(jackMissedAt<0)jackMissedAt=now;
        if(now-jackMissedAt>400){phase=0;phaseAt=-1;jackFeetRequired=false;jackClosedFeet=Double.NaN;}
        return result(false,msg);
    }
    private Result updateJack(Frame f,long now){
        if(f==null)return jackMiss(now,"Face the camera; show shoulders and both hands.");
        P ls=f.at(11),rs=f.at(12),lw=f.at(15),rw=f.at(16),nose=f.at(0),la=f.at(27),ra=f.at(28);
        if(!confident(ls,.50,f)||!confident(rs,.50,f)||!confident(lw,.40,f)||!confident(rw,.40,f))
            return jackMiss(now,"Keep both shoulders and hands in view.");
        double sw=Math.abs(ls.x-rs.x);
        if(sw<Math.max(10,f.width*.07)||Math.abs(ls.y-rs.y)>sw*.65)
            return jackMiss(now,"Face the camera, with both shoulders visible.");
        // A single valid endpoint is accepted: fast jumping jacks often only
        // appear once per endpoint at mobile inference frame rates.
        double shoulderY=(ls.y+rs.y)/2;
        double highLine=shoulderY-sw*.48;
        if(confident(nose,.45,f))highLine=Math.min(highLine,nose.y+sw*.12);
        boolean low=lw.y>ls.y+sw*.28&&rw.y>rs.y+sw*.28;
        boolean high=lw.y<=highLine&&rw.y<=highLine;
        boolean feetVisible=confident(la,.45,f)&&confident(ra,.45,f);
        double feet=feetVisible?Math.abs(la.x-ra.x)/sw:Double.NaN;
        boolean feetClosed=feetVisible&&feet<=1.45;
        if(jackMissedAt>=0&&now-jackMissedAt>400){phase=0;phaseAt=-1;jackFeetRequired=false;jackClosedFeet=Double.NaN;}
        if(jackFeetRequired&&!feetVisible)return jackMiss(now,"Keep feet in frame for this rep.");
        jackMissedAt=-1;
        if(phase!=0&&now-phaseAt>7000){phase=0;phaseAt=-1;jackFeetRequired=false;jackClosedFeet=Double.NaN;}
        if(phase==0){
            if(low&&(!feetVisible||feetClosed)){
                phase=1;phaseAt=now;jackFeetRequired=feetVisible;jackClosedFeet=feet;
                return result(true,jackFeetRequired?"Ready! Raise both hands overhead and spread feet.":"Arms-only mode: raise both hands overhead.");
            }
            return result(true,"Start with both hands down and feet together.");
        }
        String mode=jackFeetRequired?"":" (arms only)";
        if(phase==1){
            boolean spread=!jackFeetRequired||(feet>=1.35&&feet>=jackClosedFeet+.38);
            if(high&&spread&&now-phaseAt>=100){phase=2;phaseAt=now;return result(true,"Great! Arms down, feet together."+mode);}
            if(high&&!spread)return result(true,"Spread your feet a little wider.");
            return result(true,"Raise both hands overhead."+mode);
        }
        if(low&&(!jackFeetRequired||feetClosed)&&now-phaseAt>=100){
            count++;phase=1;phaseAt=now;jackFeetRequired=feetVisible;jackClosedFeet=feet;
            return result(true,count>=goal?"Quest complete!":"Nice! Next rep."+mode);
        }
        return result(true,"Bring both hands down and feet together."+mode);
    }

    /** Monotonic timestamps in ms. No missing-time credit or phase bridging. */
    public Result update(Frame f,long now){
        if(count>=goal)return result(true,"Quest complete!");
        if(last>=0 && (now<=last || now-last>650)){interrupt();calibrationFrames=0;}
        long dt=last<0?0:Math.min(250,now-last);last=now;
        if(kind==Kind.PLANK)return updateFrontPlank(f,now);
        if(kind==Kind.JACK)return updateJack(f,now);
        if(f==null){calibrationFrames=0;return invalid(kind==Kind.PUSHUP?"Keep both shoulders visible.":"Step back until the required joints are visible.");}
        int state=0; // 1=start, 2=bottom/open, 3=valid transition
        if(kind==Kind.PUSHUP){
            P l=f.at(11),r=f.at(12);
            if(l==null||r==null||l.c<.50||r.c<.50||!Double.isFinite(l.x)||!Double.isFinite(l.y)||!Double.isFinite(r.x)||!Double.isFinite(r.y)){calibrationFrames=0;return invalid("Show both shoulders to the camera.");}
            double midX=(l.x+r.x)/2,midY=(l.y+r.y)/2,sw=Math.abs(r.x-l.x);
            if(sw<f.width*.15||sw>f.width*.85||midX<f.width*.20||midX>f.width*.80||midY<f.height*.12||midY>f.height*.90||Math.abs(l.y-r.y)>sw*.23){
                calibrationFrames=0;return invalid("Center both shoulders and keep them level.");
            }
            if(!calibrated()){
                if(midY>f.height*.72||midY+sw*.30>f.height*.88){calibrationFrames=0;return invalid("Raise or tilt your phone so shoulders have room to move down.");}
                if(calibrationFrames==0||Math.abs(midY-calibrationY)>sw*.07||Math.abs(midX-calibrationX)>sw*.07||Math.abs(sw-calibrationWidth)>sw*.12){
                    calibrationFrames=1;calibrationX=midX;calibrationY=midY;calibrationWidth=sw;
                    return result(false,"Start with arms straight. Hold still to set the top line.");
                }
                calibrationFrames++;
                if(calibrationFrames<4)return result(false,"Hold your starting position…");
                startX=calibrationX;startY=calibrationY;startWidth=calibrationWidth;
            }
            if(Math.abs(midX-startX)>startWidth*.28||sw<startWidth*.65||sw>startWidth*1.55||midY<startY-startWidth*.22)
                return invalid("Keep centered on the guide; recalibrate if you moved the phone.");
            double drop=(midY-startY)/startWidth;
            state=drop<=.10?1:drop>=.28?2:3;
        }else{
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
