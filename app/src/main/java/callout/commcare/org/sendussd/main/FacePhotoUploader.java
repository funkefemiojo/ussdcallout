package callout.commcare.org.sendussd.main;

import org.json.JSONObject;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.*;
import timber.log.Timber;

/**
 * FacePhotoUploader
 * ══════════════════
 * Submits a face photo to CommCare using the OpenRosa Form Submission API.
 * This is the same mechanism CommCare mobile uses to save photos.
 *
 * Endpoint: POST /a/{domain}/receiver/
 * Content-Type: multipart/form-data
 * Fields:
 *   xml_submission_file  = XForm XML that updates the case
 *   {attachment_name}    = JPEG file bytes
 */
public class FacePhotoUploader {

    private final String serverUrl;
    private final String domain;
    private final String authToken;

    public static class Result {
        public final boolean success;
        public final String  message;
        Result(boolean s, String m) { success = s; message = m; }
    }

    public FacePhotoUploader(String serverUrl, String domain, String authToken) {
        this.serverUrl = serverUrl.endsWith("/")
                ? serverUrl.substring(0, serverUrl.length() - 1) : serverUrl;
        this.domain    = domain;
        this.authToken = authToken;
    }

    public Result upload(String caseId, File photo, String attachmentName) {
        String url      = serverUrl + "/a/" + domain + "/receiver/";
        String boundary = "----USSDCapture" + System.currentTimeMillis();
        String CRLF     = "\r\n";
        String now      = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).format(new Date());
        String uuid     = UUID.randomUUID().toString();

        // Build the XForm XML that updates the case with the photo attachment
        String xml = "<?xml version='1.0' ?>"
            + "<data xmlns=\"http://openrosa.org/formdesigner/ussd-face-capture\""
            + " uiVersion=\"1\" version=\"1\" name=\"Face Capture\">"
            + "<worker_face_photo>" + attachmentName + "</worker_face_photo>"
            + "<n0:case case_id=\"" + caseId + "\""
            + " date_modified=\"" + now + "\""
            + " xmlns:n0=\"http://commcarehq.org/case/transaction/v2\">"
            + "<n0:update>"
            + "<n0:worker_face_photo>" + attachmentName + "</n0:worker_face_photo>"
            + "</n0:update>"
            + "<n0:attachment>"
            + "<n0:worker_face_photo from=\"local\" name=\"" + attachmentName + "\"/>"
            + "</n0:attachment>"
            + "</n0:case>"
            + "<n1:meta xmlns:n1=\"http://openrosa.org/jr/xforms\">"
            + "<n1:deviceID>USSD_CALLOUT_APP</n1:deviceID>"
            + "<n1:timeStart>" + now + "</n1:timeStart>"
            + "<n1:timeEnd>" + now + "</n1:timeEnd>"
            + "<n1:username>ussd_callout</n1:username>"
            + "<n1:instanceID>" + uuid + "</n1:instanceID>"
            + "</n1:meta>"
            + "</data>";

        Timber.d("Submitting photo to: %s", url);

        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setDoInput(true);
            conn.setDoOutput(true);
            conn.setUseCaches(false);
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(90000);
            conn.setRequestProperty("Authorization", authToken);
            conn.setRequestProperty("Content-Type",
                    "multipart/form-data; boundary=" + boundary);

            DataOutputStream out = new DataOutputStream(conn.getOutputStream());

            // Part 1: XML submission
            out.writeBytes("--" + boundary + CRLF);
            out.writeBytes("Content-Disposition: form-data; name=\"xml_submission_file\";"
                    + " filename=\"form.xml\"" + CRLF);
            out.writeBytes("Content-Type: text/xml" + CRLF + CRLF);
            out.write(xml.getBytes(StandardCharsets.UTF_8));
            out.writeBytes(CRLF);

            // Part 2: photo file
            out.writeBytes("--" + boundary + CRLF);
            out.writeBytes("Content-Disposition: form-data; name=\"" + attachmentName
                    + "\"; filename=\"" + attachmentName + "\"" + CRLF);
            out.writeBytes("Content-Type: image/jpeg" + CRLF + CRLF);

            FileInputStream fis = new FileInputStream(photo);
            byte[] buf = new byte[8192]; int n;
            while ((n = fis.read(buf)) != -1) out.write(buf, 0, n);
            fis.close();

            out.writeBytes(CRLF + "--" + boundary + "--" + CRLF);
            out.flush();
            out.close();

            int code = conn.getResponseCode();
            Timber.d("HTTP %d", code);

            // CommCare returns 201 on successful submission
            if (code == 201 || code == 200) {
                return new Result(true, "Photo saved to case successfully");
            }

            InputStream err = conn.getErrorStream();
            String body = err != null
                    ? new String(err.readAllBytes(), StandardCharsets.UTF_8) : "";
            return new Result(false, "HTTP " + code + ": " + parseError(body));

        } catch (Exception e) {
            Timber.e(e, "Upload error");
            return new Result(false, "Network error: " + e.getMessage());
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private String parseError(String body) {
        try {
            JSONObject j = new JSONObject(body);
            if (j.has("error"))   return j.getString("error");
            if (j.has("message")) return j.getString("message");
        } catch (Exception ignored) {}
        return body.length() > 150 ? body.substring(0, 150) + "..." : body;
    }
}
