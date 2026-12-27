package com.mambo.questling;
public class EngineSmoke {
  static int assertions=0;
  static void check(boolean b,String msg){assertions++;if(!b)throw new AssertionError(msg);}
  static PoseEngine.P p(double x,double y){return new PoseEngine.P(x,y,0.99);}
  static PoseEngine.Frame sidePlank(boolean down,boolean bad){
    PoseEngine.P[] a=new PoseEngine.P[33];
    a[11]=p(140,down?120:80);a[13]=down?p(100,150):p(140,120);a[15]=p(140,160);
    a[23]=p(230,bad?220:down?123:90);a[25]=p(300,down?125:100);a[27]=p(370,down?127:110);
    return new PoseEngine.Frame(a);
  }
  static PoseEngine.Frame push(boolean down,boolean bad){
    PoseEngine.P[] a=new PoseEngine.P[33];
    // Camera-facing shoulders ONLY. No hips, knees, ankles or hands in view.
    a[11]=p(220,down?267:210);a[12]=p(420,bad?390:down?267:210);
    return new PoseEngine.Frame(a,640,480);
  }
  static long calibrate(PoseEngine e){long t=100;for(int i=0;i<5;i++){e.update(push(false,false),t);t+=150;}return t;}
  static void move(PoseEngine e,PoseEngine.Frame f,long t){e.update(f,t);e.update(f,t+150);}
  static PoseEngine.Frame squat(boolean down){
    PoseEngine.P[] a=new PoseEngine.P[33];a[11]=p(130,down?80:40);a[23]=p(down?80:130,down?180:140);a[25]=p(down?150:130,down?190:220);a[27]=p(down?145:130,300);return new PoseEngine.Frame(a);
  }
  static PoseEngine.Frame jack(boolean open){
    PoseEngine.P[] a=new PoseEngine.P[33];a[0]=p(200,83);a[11]=p(160,120);a[12]=p(240,120);a[13]=p(open?125:165,open?85:170);a[14]=p(open?275:235,open?85:170);
    a[15]=p(open?90:170,open?50:220);a[16]=p(open?310:230,open?50:220);
    a[23]=p(170,230);a[24]=p(230,230);a[27]=p(open?95:185,350);a[28]=p(open?305:215,350);return new PoseEngine.Frame(a);
  }
  static void sequence(PoseEngine e,PoseEngine.Frame top,PoseEngine.Frame bottom){
    e.update(top,100);e.update(top,250);e.update(bottom,500);e.update(bottom,650);e.update(top,900);e.update(top,1050);
  }
  public static void main(String[] args){
    PoseEngine e=new PoseEngine(PoseEngine.Kind.PUSHUP,1);long t=calibrate(e);move(e,push(true,false),t+150);move(e,push(false,false),t+450);check(e.getCount()==1,"shoulder-only front pushup");
    e=new PoseEngine(PoseEngine.Kind.PUSHUP,2);t=calibrate(e);for(int i=0;i<10;i++)e.update(push(false,false),t+i*150);check(e.getCount()==0,"static top not a rep");
    e=new PoseEngine(PoseEngine.Kind.PUSHUP,2);for(int i=0;i<10;i++)e.update(push(true,false),100+i*150);check(e.getCount()==0,"static down not a rep");
    e=new PoseEngine(PoseEngine.Kind.PUSHUP,2);t=calibrate(e);e.update(push(true,false),t+150);move(e,push(false,false),t+300);check(e.getCount()==0,"partial/no stable bottom");
    e=new PoseEngine(PoseEngine.Kind.PUSHUP,2);t=calibrate(e);move(e,push(true,false),t);e.update(null,t+300);move(e,push(false,false),t+450);check(e.getCount()==0,"leave frame in rep");
    e=new PoseEngine(PoseEngine.Kind.PUSHUP,2);t=calibrate(e);move(e,push(true,false),t);e.update(push(false,true),t+300);move(e,push(false,false),t+450);check(e.getCount()==0,"uneven shoulders");
    e=new PoseEngine(PoseEngine.Kind.PUSHUP,2);t=calibrate(e);move(e,push(true,false),t);move(e,push(false,false),t+1600);check(e.getCount()==0,"missing camera gap");
    e=new PoseEngine(PoseEngine.Kind.PUSHUP,2);t=calibrate(e);check(e.calibrated(),"top calibration");check(Math.abs(e.guideY()-210)<1,"top guide");e.recalibrate();check(!e.calibrated(),"recalibration clears guide");
    e=new PoseEngine(PoseEngine.Kind.SQUAT,1);sequence(e,squat(false),squat(true));check(e.getCount()==1,"full squat");
    e=new PoseEngine(PoseEngine.Kind.JACK,1);sequence(e,jack(false),jack(true));check(e.getCount()==1,"full jack");
    PoseEngine.Frame halfJack=jack(true);halfJack.p[15]=p(90,100);halfJack.p[16]=p(310,100);
    e=new PoseEngine(PoseEngine.Kind.JACK,1);sequence(e,jack(false),halfJack);check(e.getCount()==0,"hands below head do not count as a full jack");
    PoseEngine.Frame lowConfidence=push(false,false);lowConfidence.p[12]=new PoseEngine.P(420,210,.1);
    e=new PoseEngine(PoseEngine.Kind.PUSHUP,1);t=calibrate(e);move(e,push(true,false),t);e.update(lowConfidence,t+300);move(e,push(false,false),t+450);check(e.getCount()==0,"low confidence invalidates unfinished rep");
    PoseEngine.Frame shortDrop=push(false,false);shortDrop.p[11]=p(220,235);shortDrop.p[12]=p(420,235);
    e=new PoseEngine(PoseEngine.Kind.PUSHUP,1);t=calibrate(e);move(e,shortDrop,t);move(e,push(false,false),t+450);check(e.getCount()==0,"shallow dip not counted");
    e=new PoseEngine(PoseEngine.Kind.PUSHUP,2);t=calibrate(e);move(e,push(true,false),t);move(e,push(false,false),t+300);move(e,push(true,false),t+600);move(e,push(false,false),t+900);check(e.getCount()==2,"consecutive pushups count once each");
    e=new PoseEngine(PoseEngine.Kind.PLANK,2);for(int i=0;i<12;i++)e.update(push(false,false),100+i*250);check(e.getCount()==2,"front plank shoulders only");
    e=new PoseEngine(PoseEngine.Kind.PLANK,3);for(int i=0;i<9;i++)e.update(push(false,false),100+i*250);check(e.getCount()==1,"front plank partial hold");e.update(null,2600);check(e.getCount()==0,"sustained tracking loss resets");
    e=new PoseEngine(PoseEngine.Kind.PLANK,3);for(int i=0;i<9;i++)e.update(push(false,false),100+i*250);e.update(push(true,false),2250);check(e.getCount()==1,"brief bad frame pauses hold");e.update(push(true,false),2600);check(e.getCount()==0,"sustained shoulder drop resets");
    e=new PoseEngine(PoseEngine.Kind.PLANK,3);for(int i=0;i<9;i++)e.update(push(false,false),100+i*250);e.update(push(false,false),3500);check(e.getCount()==0,"no missing time");
    e=new PoseEngine(PoseEngine.Kind.PLANK,3);for(int i=0;i<8;i++)e.update(push(false,true),100+i*250);check(e.getCount()==0,"tilted shoulders never start timer");
    e=new PoseEngine(PoseEngine.Kind.PLANK,3);for(int i=0;i<9;i++)e.update(push(false,false),100+i*250);e.recalibrate();check(e.getCount()==0&&!e.calibrated(),"plank recalibration resets hold");

    PoseEngine.Frame armsDown=jack(false),armsUp=jack(true);
    for(int k:new int[]{0,13,14,23,24,27,28}){armsDown.p[k]=null;armsUp.p[k]=null;}
    e=new PoseEngine(PoseEngine.Kind.JACK,2);e.update(armsDown,100);e.update(armsUp,300);e.update(armsDown,500);e.update(armsUp,700);e.update(armsDown,900);check(e.getCount()==2,"fast arms-only jacks");
    e=new PoseEngine(PoseEngine.Kind.JACK,2);for(int i=0;i<9;i++)e.update(armsUp,100+i*150);check(e.getCount()==0,"static overhead not counted");
    PoseEngine.Frame feetNeverOpen=jack(true);feetNeverOpen.p[27]=p(185,350);feetNeverOpen.p[28]=p(215,350);
    e=new PoseEngine(PoseEngine.Kind.JACK,1);sequence(e,jack(false),feetNeverOpen);check(e.getCount()==0,"visible feet must spread");
    e=new PoseEngine(PoseEngine.Kind.JACK,1);e.update(jack(false),100);e.update(armsUp,300);e.update(jack(false),500);check(e.getCount()==0,"visible feet cannot disappear to bypass check");
    e=new PoseEngine(PoseEngine.Kind.JACK,1);e.update(jack(false),100);e.update(jack(true),300);e.update(null,450);e.update(jack(false),950);check(e.getCount()==0,"long tracking loss resets jack");
    PoseEngine.Frame bentOpen=jack(true);bentOpen.p[13]=null;bentOpen.p[14]=null;for(int k:new int[]{15,16}){PoseEngine.P old=bentOpen.p[k];bentOpen.p[k]=new PoseEngine.P(old.x,old.y,.46);}
    e=new PoseEngine(PoseEngine.Kind.JACK,1);e.update(jack(false),100);e.update(bentOpen,300);e.update(jack(false),500);check(e.getCount()==1,"one valid high frame with missing elbows");
    check(Math.abs(DistanceParser.kilometers("Morning run\n2.50 km\n5:30 /km")-2.5)<.001,"distance with pace");
    check(DistanceParser.kilometers("Pace 5:30 /km")<0,"pace not distance");
    check(DistanceParser.kilometers("Speed 10 km/h")<0,"speed not distance");
    check(Math.abs(DistanceParser.kilometers("Distance 2 mi")-3.218688)<.001,"miles conversion");
    check(DistanceParser.kilometers("Total 2,5 km")==2.5,"comma decimal");
    check(DistanceParser.kilometers("No distances here")<0,"missing evidence");
    int index=-1;java.util.Set<String> seen=new java.util.HashSet<>();
    for(int i=0;i<WelcomeQuotes.LINES.length;i++){int next=WelcomeQuotes.next(index);check(seen.add(WelcomeQuotes.LINES[next]),"unique welcome quote");if(index>=0)check(WelcomeQuotes.expression(index)!=WelcomeQuotes.expression(next),"different face");index=next;}
    check(WelcomeQuotes.next(index)==0&&WelcomeQuotes.expression(index)!=WelcomeQuotes.expression(0),"rotate quotes and face after cycle");
    System.out.println("PASS: "+assertions+" synthetic logic checks");
  }
}
