package callout.commcare.org.sendussd.main;
import android.content.Context;
import android.graphics.*;
import android.util.AttributeSet;
import android.view.View;
import androidx.annotation.Nullable;
public class FaceOverlayView extends View {
    public enum State { IDLE, FACE_DETECTED, FACE_CENTRED, COUNTDOWN, SUCCESS, ERROR }
    private State state = State.IDLE;
    private int countdown = 0;
    private String errorMsg = "";
    private final Paint scrim = new Paint(), oval = new Paint(),
            label = new Paint(), cd = new Paint();
    private final RectF ovalRect = new RectF();
    public FaceOverlayView(Context c) { super(c); init(); }
    public FaceOverlayView(Context c, @Nullable AttributeSet a) { super(c,a); init(); }
    public FaceOverlayView(Context c, @Nullable AttributeSet a, int d) { super(c,a,d); init(); }
    private void init() {
        scrim.setColor(Color.argb(140,0,0,0)); scrim.setAntiAlias(true);
        oval.setStyle(Paint.Style.STROKE); oval.setStrokeWidth(6f); oval.setAntiAlias(true);
        label.setColor(Color.WHITE); label.setTextAlign(Paint.Align.CENTER);
        label.setAntiAlias(true); label.setShadowLayer(4f,0f,2f,Color.BLACK);
        cd.setColor(Color.WHITE); cd.setTextAlign(Paint.Align.CENTER);
        cd.setAntiAlias(true); cd.setFakeBoldText(true); cd.setShadowLayer(8f,0f,4f,Color.BLACK);
    }
    public void setState(State s, String m) { setState(s,0,m); }
    public void setState(State s, int c, String m) {
        state=s; countdown=c; if(m!=null) errorMsg=m; postInvalidate();
    }
    public void showError(String m) { setState(State.ERROR, m); }
    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w=getWidth(), h=getHeight();
        float ow=w*0.62f, oh=h*0.80f, cx=w/2f, cy=h*0.46f;
        ovalRect.set(cx-ow/2f, cy-oh/2f, cx+ow/2f, cy+oh/2f);
        if (state != State.SUCCESS) {
            canvas.drawRect(0,0,w,ovalRect.top,scrim);
            canvas.drawRect(0,ovalRect.bottom,w,h,scrim);
            canvas.drawRect(0,ovalRect.top,ovalRect.left,ovalRect.bottom,scrim);
            canvas.drawRect(ovalRect.right,ovalRect.top,w,ovalRect.bottom,scrim);
        }
        int oc; switch(state) {
            case FACE_DETECTED: oc=Color.rgb(255,200,0); break;
            case FACE_CENTRED: case COUNTDOWN: oc=Color.rgb(0,220,80); break;
            case SUCCESS: oc=Color.WHITE; break;
            case ERROR: oc=Color.rgb(220,50,50); break;
            default: oc=Color.rgb(180,180,180);
        }
        if (state==State.FACE_CENTRED||state==State.COUNTDOWN) {
            oval.setColor(Color.argb(60,0,220,80)); oval.setStrokeWidth(18f);
            canvas.drawOval(ovalRect,oval);
        }
        oval.setColor(oc); oval.setStrokeWidth(6f); canvas.drawOval(ovalRect,oval);
        if (state==State.COUNTDOWN && countdown>0) {
            cd.setTextSize(w*0.25f);
            canvas.drawText(String.valueOf(countdown), cx, cy+cd.getTextSize()/3f, cd);
        }
        if (state!=State.SUCCESS) {
            label.setTextSize(w*0.042f);
            String txt;
            switch(state) {
                case IDLE: txt="Position worker's face inside the oval"; break;
                case FACE_DETECTED: txt=errorMsg.isEmpty()?"Centre the face in the oval":errorMsg; break;
                case FACE_CENTRED: txt="Hold steady \u2014 auto-capture starting\u2026"; break;
                case COUNTDOWN: txt="Hold steady!"; break;
                case ERROR: txt=errorMsg.isEmpty()?"Please retake the photo":errorMsg; break;
                default: txt="";
            }
            canvas.drawText(txt, cx, ovalRect.bottom+w*0.07f, label);
        }
    }
}
