package com.mambo.questling;

import android.content.Context;
import android.graphics.*;
import android.view.View;

/** Overlay uses the same crop/rotation as CameraX preview; coordinates are upright pixels. */
final class PoseGuideView extends View {
    private final PoseEngine.Kind kind;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private PoseEngine.Frame frame;
    private PoseEngine.Result result;
    private boolean mirror, calibrated, jackFeet;
    private double gx,gy,gw,depth;
    private static final int GREEN=0xff69e599, AMBER=0xffffce76, WHITE=0xfff7fff6;
    PoseGuideView(Context context,PoseEngine.Kind kind){super(context);this.kind=kind;setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
    void update(PoseEngine.Frame f,PoseEngine.Result r,boolean mirror,PoseEngine engine){
        frame=f;result=r;this.mirror=mirror;calibrated=engine.calibrated();jackFeet=engine.jackChecksFeet();gx=engine.guideX();gy=engine.guideY();gw=engine.guideWidth();depth=engine.guideDepth();invalidate();
    }
    void clear(){frame=null;result=null;calibrated=false;invalidate();}
    private float left,top,scale,w,h;
    private float x(double v){return left+(float)(mirror?w-v:v)*scale;}
    private float y(double v){return top+(float)v*scale;}
    private void line(Canvas c,float x1,float y1,float x2,float y2,int col,float width,boolean dashed){
        paint.setColor(col);paint.setStrokeWidth(width*getResources().getDisplayMetrics().density);paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setPathEffect(dashed?new DashPathEffect(new float[]{12,9},0):null);c.drawLine(x1,y1,x2,y2,paint);paint.setPathEffect(null);
    }
    private void label(Canvas c,String s,float px,float py,int color){
        paint.setStyle(Paint.Style.FILL);paint.setTextSize(12*getResources().getDisplayMetrics().scaledDensity);paint.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        float tw=paint.measureText(s);px=Math.max(8,Math.min(getWidth()-tw-8,px));py=Math.max(18,Math.min(getHeight()-10,py));
        paint.setColor(0xb820382e);c.drawRoundRect(px-5,py-15,px+tw+5,py+5,5,5,paint);paint.setColor(color);c.drawText(s,px,py,paint);
    }
    private boolean visible(PoseEngine.P p){return p!=null&&p.c>=(kind==PoseEngine.Kind.JACK?PoseEngine.JACK_HAND_CONFIDENCE:kind==PoseEngine.Kind.PUSHUP?PoseEngine.PUSH_CONFIDENCE:kind==PoseEngine.Kind.PLANK?.50:.55)&&p.x>=0&&p.x<=w&&p.y>=0&&p.y<=h;}
    private void joint(Canvas c,int i,int color){
        PoseEngine.P p=frame.at(i);if(!visible(p))return;
        paint.setColor(color);paint.setStyle(Paint.Style.FILL);c.drawCircle(x(p.x),y(p.y),5*getResources().getDisplayMetrics().density,paint);
        paint.setColor(0xff182e27);c.drawCircle(x(p.x),y(p.y),2*getResources().getDisplayMetrics().density,paint);
    }
    private void bone(Canvas c,int a,int b,int color){PoseEngine.P p=frame.at(a),q=frame.at(b);if(visible(p)&&visible(q))line(c,x(p.x),y(p.y),x(q.x),y(q.y),color,3,false);}
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);
        if(frame==null){label(c,"Waiting for pose…",12,24,AMBER);return;}
        w=frame.width;h=frame.height;scale=Math.min(getWidth()/w,getHeight()/h);left=(getWidth()-w*scale)/2;top=(getHeight()-h*scale)/2;
        int color=result!=null&&result.valid?GREEN:AMBER;
        if(kind==PoseEngine.Kind.PUSHUP||kind==PoseEngine.Kind.PLANK){
            double cx=calibrated?gx:w*.5,cy=calibrated?gy:h*.42,span=calibrated?gw:w*.58;
            PoseEngine.P ls=frame.at(11),rs=frame.at(12);
            if(kind==PoseEngine.Kind.PUSHUP&&!calibrated&&visible(ls)&&visible(rs)){
                cx=(ls.x+rs.x)/2;cy=(ls.y+rs.y)/2;span=Math.abs(ls.x-rs.x);
            }
            float x1=x(Math.max(0,cx-span*.58)),x2=x(Math.min(w,cx+span*.58));
            line(c,x1,y(cy),x2,y(cy),color,3,true);
            label(c,calibrated?(kind==PoseEngine.Kind.PLANK?"HOLD SHOULDERS HERE":"TOP / straighten"):"HOLD BOTH SHOULDERS STILL",Math.min(x1,x2),y(cy)-10,color);
            if(calibrated&&kind==PoseEngine.Kind.PUSHUP){
                line(c,x1,y(cy+depth),x2,y(cy+depth),color,3,true);
                label(c,"BOTTOM / lower",Math.min(x1,x2),y(cy+depth)+21,color);
            }
            bone(c,11,12,color);joint(c,11,color);joint(c,12,color);
        }else{
            // Show only exercise-relevant skeleton, and a static alignment guide.
            int[][] edges=kind==PoseEngine.Kind.JACK?new int[][]{{11,12},{11,13},{13,15},{12,14},{14,16},{11,23},{12,24},{23,24},{23,25},{25,27},{24,26},{26,28}}:kind==PoseEngine.Kind.SQUAT?new int[][]{{11,23},{23,25},{25,27},{12,24},{24,26},{26,28}}:new int[][]{{11,23},{23,25},{25,27},{11,13},{13,15},{12,24},{24,26},{26,28},{12,14},{14,16}};
            if(kind==PoseEngine.Kind.SQUAT){
                int side=visible(frame.at(25))&&visible(frame.at(27))?0:1;
                PoseEngine.P knee=frame.at(25+side),ankle=frame.at(27+side);
                if(visible(knee)&&visible(ankle)){
                    line(c,x(Math.max(0,knee.x-w*.20)),y(knee.y),x(Math.min(w,knee.x+w*.20)),y(knee.y),color,2,true);
                    label(c,"Lower hips toward knee line",left+10,y(knee.y)-10,color);
                    line(c,x(ankle.x),y(h*.12),x(ankle.x),y(ankle.y),color,2,true);
                }else label(c,"Side view: shoulders to ankles",left+10,top+22,color);
            }else{
                PoseEngine.P nose=frame.at(0),ls=frame.at(11),rs=frame.at(12),la=frame.at(27),ra=frame.at(28);
                if(visible(ls)&&visible(rs)){
                    double mid=(ls.x+rs.x)/2,span=Math.abs(ls.x-rs.x),high=PoseEngine.jackHighLine(frame);
                    line(c,x(Math.max(0,mid-span)),y(high),x(Math.min(w,mid+span)),y(high),color,2,true);
                    label(c,"Raise both hands above",left+10,y(high)-10,color);
                    double low=Math.max(ls.y,rs.y)+span*.18;
                    line(c,x(Math.max(0,mid-span)),y(low),x(Math.min(w,mid+span)),y(low),color,2,true);
                    label(c,"Return hands below",left+10,y(low)+18,color);
                    if(jackFeet&&PoseEngine.confident(la,PoseEngine.JACK_FOOT_CONFIDENCE,frame)&&PoseEngine.confident(ra,PoseEngine.JACK_FOOT_CONFIDENCE,frame)){
                        double floor=(la.y+ra.y)/2;
                        line(c,x(Math.max(0,mid-span)),y(floor),x(Math.min(w,mid+span)),y(floor),color,2,true);
                        label(c,"Feet wide, then together",left+10,y(floor)-10,color);
                    }
                    label(c,jackFeet?"ARMS + FEET":"ARMS-ONLY ESTIMATE",left+10,top+22,color);
                }else label(c,"Face camera: shoulders and hands",left+10,top+22,color);
            }
            for(int[] edge:edges){bone(c,edge[0],edge[1],color);joint(c,edge[0],color);joint(c,edge[1],color);}
            if(kind==PoseEngine.Kind.JACK){
                for(int side=0;side<2;side++){
                    PoseEngine.P hand=PoseEngine.jackHand(frame,side);
                    if(hand!=null&&hand!=frame.at(15+side)){
                        PoseEngine.P elbow=frame.at(13+side);
                        if(visible(elbow))line(c,x(elbow.x),y(elbow.y),x(hand.x),y(hand.y),color,3,false);
                        paint.setColor(color);c.drawCircle(x(hand.x),y(hand.y),5*getResources().getDisplayMetrics().density,paint);
                    }
                }
            }
        }
    }
}
