package in.kaushik.spendtap;

import android.accessibilityservice.AccessibilityService;
import android.graphics.Bitmap;
import android.graphics.Rect;
import android.hardware.HardwareBuffer;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.Text;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;
import java.util.Collections;
import java.util.List;

final class UberOcr {
    interface Result {
        void onResult(List<Receipt.Hit> hits, String error, String stats);
    }
    private final TextRecognizer recognizer =
            TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);

    void capture(AccessibilityService service, int windowId, int app, Result result) {
        service.takeScreenshotOfWindow(windowId, service.getMainExecutor(),
                new AccessibilityService.TakeScreenshotCallback() {
                    @Override public void onSuccess(AccessibilityService.ScreenshotResult screenshot) {
                        Bitmap pixels = null;
                        try (HardwareBuffer buffer = screenshot.getHardwareBuffer()) {
                            Bitmap hardware = Bitmap.wrapHardwareBuffer(buffer, screenshot.getColorSpace());
                            if (hardware != null) {
                                try {
                                    pixels = hardware.copy(Bitmap.Config.ARGB_8888, false);
                                } finally {
                                    hardware.recycle();
                                }
                            }
                        } catch (RuntimeException ignored) {
                            // The window may have closed during capture.
                        }
                        if (pixels == null) {
                            onFailure(0);
                            return;
                        }
                        Bitmap input = pixels;
                        try {
                            recognizer.process(InputImage.fromBitmap(input, 0))
                                    .addOnCompleteListener(service.getMainExecutor(), task -> {
                                        try {
                                            if (task.isSuccessful()) {
                                                read(task.getResult(), input, service, app, result);
                                            } else {
                                                result.onResult(Collections.emptyList(), "Could not read this screen.", "ocr=task_failed");
                                            }
                                        } finally {
                                            input.recycle();
                                        }
                                    });
                        } catch (RuntimeException error) {
                            input.recycle();
                            result.onResult(Collections.emptyList(), "Could not read this screen.", "ocr=exception");
                        }
                    }

                    @Override public void onFailure(int errorCode) {
                        if (errorCode == AccessibilityService.ERROR_TAKE_SCREENSHOT_INTERVAL_TIME_SHORT) {
                            result.onResult(Collections.emptyList(), null, "ocr=rate_limit");
                            return;
                        }
                        result.onResult(Collections.emptyList(), "Android could not capture screen (code " + errorCode + "). Try again.", "ocr=fail_" + errorCode);
                    }
                });
    }

    private static boolean isSuspectRupeeChar(char c) {
        return c == '7' || c == '2' || c == '?' || c == 'R' || c == 'r' || c == 'F' || c == 'f'
                || c == '\u096d' || c == '\u20ac' || c == '\u00a3';
    }

    private static boolean matchesRupeePixels(Bitmap bitmap, Rect box) {
        if (box == null || bitmap == null) return false;
        int pad = 2;
        int left = Math.max(0, box.left - pad);
        int top = Math.max(0, box.top - pad);
        int right = Math.min(bitmap.getWidth(), box.right + pad);
        int bottom = Math.min(bitmap.getHeight(), box.bottom + pad);
        int w = right - left, h = bottom - top;
        if (w < 6 || h < 8 || w > 240 || h > 240) return false;
        int[] pixels = new int[w * h];
        bitmap.getPixels(pixels, 0, w, left, top, w, h);
        return Receipt.isRupeeGlyph(pixels, w, h);
    }

    // ML Kit's Latin OCR model often misreads '₹' as '7', turning '₹643' into '7643'.
    // When a line sits on a total row without an explicit currency symbol, verify
    // the leading glyph directly from the screenshot pixels before replacing it with '₹'.
    private static String normalizeLineText(Text.Line line, Bitmap bitmap, boolean nearTotalRow) {
        String raw = line.getText();
        if (raw == null || raw.isEmpty()) return "";
        if (Receipt.MONEY.matcher(raw).find()) return raw;
        if (!nearTotalRow && !Receipt.TOTAL.matcher(raw).find()) return raw;
        List<Text.Element> elements = line.getElements();
        if (elements == null || elements.isEmpty()) return raw;
        int searchFrom = 0;
        if (Receipt.TOTAL.matcher(raw).find()) {
            java.util.regex.Matcher m = Receipt.TOTAL.matcher(raw);
            if (m.find()) searchFrom = m.end();
        }
        StringBuilder out = new StringBuilder(raw);
        boolean changed = false;
        int offset = 0;
        for (int i = 0; i < elements.size(); i++) {
            Text.Element el = elements.get(i);
            String et = el.getText();
            if (et == null || et.isEmpty()) continue;
            int idx = raw.indexOf(et, offset);
            if (idx < 0) continue;
            offset = idx + et.length();
            if (idx < searchFrom) continue;
            char first = et.charAt(0);
            if (!isSuspectRupeeChar(first)) continue;
            boolean followedByDigits = (et.length() >= 2 && Character.isDigit(et.charAt(1)))
                    || (et.length() == 1 && i + 1 < elements.size()
                    && elements.get(i + 1).getText() != null
                    && !elements.get(i + 1).getText().isEmpty()
                    && Character.isDigit(elements.get(i + 1).getText().charAt(0)));
            if (!followedByDigits) continue;
            Rect glyphBox = null;
            List<Text.Symbol> syms = el.getSymbols();
            if (syms != null && !syms.isEmpty()) {
                glyphBox = syms.get(0).getBoundingBox();
            }
            if (glyphBox == null) glyphBox = el.getBoundingBox();
            if (matchesRupeePixels(bitmap, glyphBox)) {
                out.setCharAt(idx, '\u20b9');
                changed = true;
                break;
            }
        }
        return changed ? out.toString() : raw;
    }

    private void read(Text text, Bitmap bitmap, AccessibilityService service, int app, Result result) {
        float density = service.getResources().getDisplayMetrics().density;
        List<Text.Line> allLines = new java.util.ArrayList<>();
        List<Integer> totalYs = new java.util.ArrayList<>();
        for (Text.TextBlock block : text.getTextBlocks()) {
            for (Text.Line line : block.getLines()) {
                Rect bounds = line.getBoundingBox();
                if (bounds == null) continue;
                allLines.add(line);
                if (Receipt.TOTAL.matcher(line.getText()).find()) {
                    totalYs.add(Math.round(bounds.centerY() / density));
                }
            }
        }
        int lineCount = allLines.size();
        if (app == 3) {
            Receipt.VisualOrders orders = new Receipt.VisualOrders();
            for (Text.Line line : allLines) {
                Rect bounds = line.getBoundingBox();
                int cy = Math.round(bounds.centerY() / density);
                boolean nearTotal = false;
                for (int ty : totalYs) {
                    if (Math.abs(ty - cy) <= 12) { nearTotal = true; break; }
                }
                String lineText = normalizeLineText(line, bitmap, nearTotal);
                orders.add(
                        lineText,
                        Math.round(bounds.left / density),
                        Math.round(bounds.right / density),
                        Math.round(bounds.top / density),
                        Math.round(bounds.bottom / density));
            }
            List<Receipt.Hit> hits = orders.results();
            result.onResult(hits, null, "ocr=swiggy lines=" + lineCount + " st=" + orders.statuses + " tot=" + orders.totals + " can=" + orders.cancelled + " hits=" + hits.size());
            return;
        }
        Receipt.Trips trips = new Receipt.Trips();
        for (Text.Line line : allLines) {
            Rect bounds = line.getBoundingBox();
            int cy = Math.round(bounds.centerY() / density);
            boolean nearTotal = false;
            for (int ty : totalYs) {
                if (Math.abs(ty - cy) <= 12) { nearTotal = true; break; }
            }
            String lineText = normalizeLineText(line, bitmap, nearTotal);
            trips.add(
                    lineText,
                    Math.round(bounds.left / density),
                    Math.round(bounds.right / density),
                    Math.round(bounds.top / density),
                    Math.round(bounds.bottom / density));
        }
        List<Receipt.Hit> hits = trips.results();
        result.onResult(hits, null, "ocr=uber lines=" + lineCount + " blk=" + trips.blockedCount + " hits=" + hits.size());
    }

    void close() {
        recognizer.close();
    }
}