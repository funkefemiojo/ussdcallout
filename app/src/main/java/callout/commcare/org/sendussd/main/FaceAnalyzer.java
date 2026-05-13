package callout.commcare.org.sendussd.main;
import androidx.annotation.NonNull;
import androidx.camera.core.ImageAnalysis;
import androidx.camera.core.ImageProxy;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.face.Face;
import com.google.mlkit.vision.face.FaceDetection;
import com.google.mlkit.vision.face.FaceDetector;
import com.google.mlkit.vision.face.FaceDetectorOptions;
import java.util.List;
import timber.log.Timber;
public class FaceAnalyzer implements ImageAnalysis.Analyzer {
    private final FaceDetector detector = FaceDetection.getClient(
            new FaceDetectorOptions.Builder()
                    .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE)
                    .setMinFaceSize(0.20f).enableTracking().build());
    public interface Listener { void onFacesDetected(List<Face> faces, int w, int h); }
    private final Listener listener;
    public FaceAnalyzer(Listener l) { this.listener = l; }
    @Override
    public void analyze(@NonNull ImageProxy imageProxy) {
        if (imageProxy.getImage() == null) { imageProxy.close(); return; }
        int r = imageProxy.getImageInfo().getRotationDegrees();
        InputImage img = InputImage.fromMediaImage(imageProxy.getImage(), r);
        int w = (r==90||r==270) ? imageProxy.getHeight() : imageProxy.getWidth();
        int h = (r==90||r==270) ? imageProxy.getWidth()  : imageProxy.getHeight();
        detector.process(img)
                .addOnSuccessListener(faces -> listener.onFacesDetected(faces, w, h))
                .addOnFailureListener(e -> Timber.e(e, "Face detect failed"))
                .addOnCompleteListener(t -> imageProxy.close());
    }
}
