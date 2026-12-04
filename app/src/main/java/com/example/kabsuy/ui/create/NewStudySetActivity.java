package com.example.kabsuy.ui.create;

import android.content.ActivityNotFoundException;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.core.content.FileProvider;

import com.example.kabsuy.R;
import com.example.kabsuy.ai.GeminiService;
import com.example.kabsuy.data.StudySetRepository;
import com.example.kabsuy.data.model.StudySet;
import com.example.kabsuy.ui.BaseActivity;
import com.example.kabsuy.ui.set.StudySetActivity;
import com.example.kabsuy.util.FileUtils;
import com.example.kabsuy.util.ImageUtils;
import com.example.kabsuy.util.ResultCallback;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Creates a study set from typed text, a PDF, or photos.
 * PDFs and photos are sent to Gemini once to turn them into plain-text notes; only that text is
 * saved (Firebase Storage would need the paid Blaze plan).
 */
public class NewStudySetActivity extends BaseActivity {

    /** Gemini's request limit is 20 MB, and files grow by about a third when encoded for sending. */
    private static final long MAX_UPLOAD_BYTES = 14L * 1024 * 1024;
    private static final int MAX_PHOTOS = 5;
    private static final int PHOTO_MAX_SIDE_PX = 1600;
    /** Keeps each study set well under Firestore's 1 MB document limit. */
    public static final int MAX_NOTES_CHARS = 100_000;

    private static final String STATE_MODE = "mode";
    private static final String STATE_PDF = "pdf";
    private static final String STATE_PHOTOS = "photos";
    private static final String STATE_CAMERA = "camera";

    private final ExecutorService background = Executors.newSingleThreadExecutor();
    private final StudySetRepository repository = new StudySetRepository();
    private GeminiService gemini;

    private TextInputLayout titleLayout;
    private TextInputEditText titleInput;
    private TextInputLayout notesLayout;
    private TextInputEditText notesInput;
    private View textPanel;
    private View pdfPanel;
    private View photosPanel;
    private TextView pdfName;
    private TextView photoCount;
    private LinearProgressIndicator progress;
    private TextView status;
    private MaterialButton createButton;
    private MaterialButtonToggleGroup modeToggle;

    private String mode = StudySet.SOURCE_TEXT;
    private Uri pdfUri;
    private ArrayList<Uri> photoUris = new ArrayList<>();
    private Uri pendingCameraUri;

    private final ActivityResultLauncher<String[]> pickPdf =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri != null) {
                    pdfUri = uri;
                    showPdfName();
                }
            });

    private final ActivityResultLauncher<PickVisualMediaRequest> pickPhotos =
            registerForActivityResult(new ActivityResultContracts.PickMultipleVisualMedia(MAX_PHOTOS), uris -> {
                for (Uri uri : uris) {
                    if (photoUris.size() < MAX_PHOTOS) {
                        photoUris.add(uri);
                    }
                }
                showPhotoCount();
            });

    private final ActivityResultLauncher<Uri> takePhoto =
            registerForActivityResult(new ActivityResultContracts.TakePicture(), saved -> {
                if (Boolean.TRUE.equals(saved) && pendingCameraUri != null && photoUris.size() < MAX_PHOTOS) {
                    photoUris.add(pendingCameraUri);
                    showPhotoCount();
                }
                pendingCameraUri = null;
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setUpScreen(R.layout.activity_new_study_set, getString(R.string.title_new_study_set), true);
        gemini = new GeminiService();

        titleLayout = findViewById(R.id.layout_title);
        titleInput = findViewById(R.id.input_title);
        notesLayout = findViewById(R.id.panel_text);
        notesInput = findViewById(R.id.input_notes);
        textPanel = notesLayout; // the text panel is the notes field itself
        pdfPanel = findViewById(R.id.panel_pdf);
        photosPanel = findViewById(R.id.panel_photos);
        pdfName = findViewById(R.id.text_pdf_name);
        photoCount = findViewById(R.id.text_photo_count);
        progress = findViewById(R.id.progress);
        status = findViewById(R.id.text_status);
        createButton = findViewById(R.id.button_create);
        modeToggle = findViewById(R.id.toggle_mode);

        if (savedInstanceState != null) {
            restoreState(savedInstanceState);
        }

        modeToggle.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (!isChecked) {
                return;
            }
            if (checkedId == R.id.button_mode_pdf) {
                mode = StudySet.SOURCE_PDF;
            } else if (checkedId == R.id.button_mode_photos) {
                mode = StudySet.SOURCE_PHOTO;
            } else {
                mode = StudySet.SOURCE_TEXT;
            }
            showPanelForMode();
        });
        modeToggle.check(buttonIdForMode());

        findViewById(R.id.button_choose_pdf).setOnClickListener(v -> pickPdf.launch(new String[]{"application/pdf"}));
        findViewById(R.id.button_gallery).setOnClickListener(v -> pickPhotos.launch(
                new PickVisualMediaRequest.Builder()
                        .setMediaType(imagesOnly())
                        .build()));
        findViewById(R.id.button_camera).setOnClickListener(v -> openCamera());
        findViewById(R.id.button_clear_photos).setOnClickListener(v -> {
            photoUris.clear();
            showPhotoCount();
        });
        createButton.setOnClickListener(v -> create());

        showPanelForMode();
        showPdfName();
        showPhotoCount();
    }

    @SuppressWarnings("deprecation") // the typed getters need API 33; these work on every version
    private void restoreState(Bundle state) {
        mode = state.getString(STATE_MODE, StudySet.SOURCE_TEXT);
        pdfUri = state.getParcelable(STATE_PDF);
        ArrayList<Uri> saved = state.getParcelableArrayList(STATE_PHOTOS);
        if (saved != null) {
            photoUris = saved;
        }
        pendingCameraUri = state.getParcelable(STATE_CAMERA);
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(STATE_MODE, mode);
        outState.putParcelable(STATE_PDF, pdfUri);
        outState.putParcelableArrayList(STATE_PHOTOS, photoUris);
        outState.putParcelable(STATE_CAMERA, pendingCameraUri);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        background.shutdown();
    }

    // ---- Input pickers -------------------------------------------------------------------------

    /**
     * "Photos only, no videos" for the photo picker.
     *
     * ImageOnly.INSTANCE is a VisualMediaType, and the Gradle build compiles it fine. Android Studio
     * Dolphin's editor (its old Kotlin plugin) misreads that Kotlin type, though, and marks
     * setMediaType(ImageOnly.INSTANCE) as an error. Passing it through Object hides the false error
     * and changes nothing when the app runs.
     */
    private static ActivityResultContracts.PickVisualMedia.VisualMediaType imagesOnly() {
        Object imageOnly = ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE;
        return (ActivityResultContracts.PickVisualMedia.VisualMediaType) imageOnly;
    }

    private void openCamera() {
        if (photoUris.size() >= MAX_PHOTOS) {
            showError("You can add up to " + MAX_PHOTOS + " photos.");
            return;
        }
        File folder = new File(getCacheDir(), "camera");
        if (!folder.exists() && !folder.mkdirs()) {
            showError("Couldn't prepare a place to save the photo.");
            return;
        }
        File photo = new File(folder, "notes_" + System.currentTimeMillis() + ".jpg");
        pendingCameraUri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", photo);
        try {
            takePhoto.launch(pendingCameraUri);
        } catch (ActivityNotFoundException e) {
            pendingCameraUri = null;
            showError("No camera app found on this device. Use Gallery instead.");
        }
    }

    private int buttonIdForMode() {
        if (StudySet.SOURCE_PDF.equals(mode)) {
            return R.id.button_mode_pdf;
        }
        if (StudySet.SOURCE_PHOTO.equals(mode)) {
            return R.id.button_mode_photos;
        }
        return R.id.button_mode_text;
    }

    private void showPanelForMode() {
        textPanel.setVisibility(StudySet.SOURCE_TEXT.equals(mode) ? View.VISIBLE : View.GONE);
        pdfPanel.setVisibility(StudySet.SOURCE_PDF.equals(mode) ? View.VISIBLE : View.GONE);
        photosPanel.setVisibility(StudySet.SOURCE_PHOTO.equals(mode) ? View.VISIBLE : View.GONE);
    }

    private void showPdfName() {
        pdfName.setText(pdfUri == null
                ? getString(R.string.pdf_none)
                : FileUtils.getDisplayName(getContentResolver(), pdfUri));
    }

    private void showPhotoCount() {
        photoCount.setText(getString(R.string.photos_count, photoUris.size(), MAX_PHOTOS));
    }

    // ---- Creating the set ----------------------------------------------------------------------

    private void create() {
        String title = textOf(titleInput);
        titleLayout.setError(title.isEmpty() ? "Give this study set a name" : null);
        if (title.isEmpty()) {
            return;
        }

        if (StudySet.SOURCE_TEXT.equals(mode)) {
            String notes = textOf(notesInput);
            if (notes.length() < 20) {
                notesLayout.setError("Add a bit more text (at least a few sentences).");
                return;
            }
            if (notes.length() > MAX_NOTES_CHARS) {
                notesLayout.setError("That's too long. Keep it under " + MAX_NOTES_CHARS + " characters, or split it into two sets.");
                return;
            }
            notesLayout.setError(null);
            save(title, StudySet.SOURCE_TEXT, notes, false);
        } else if (StudySet.SOURCE_PDF.equals(mode)) {
            if (pdfUri == null) {
                showError("Choose a PDF first.");
                return;
            }
            createFromPdf(title, pdfUri);
        } else {
            if (photoUris.isEmpty()) {
                showError("Add at least one photo first.");
                return;
            }
            createFromPhotos(title, new ArrayList<>(photoUris));
        }
    }

    private void createFromPdf(String title, Uri uri) {
        setBusy(true, "Reading the PDF…");
        background.execute(() -> {
            try {
                byte[] bytes = FileUtils.readBytes(getContentResolver(), uri, MAX_UPLOAD_BYTES);
                runOnUiThread(() -> extractThenSave(title, StudySet.SOURCE_PDF,
                        Collections.singletonList(bytes), GeminiService.MIME_PDF));
            } catch (FileUtils.FileTooLargeException e) {
                failOnUi("That PDF is over 14 MB. Try a smaller file, or split it into parts.");
            } catch (IOException | SecurityException e) {
                failOnUi("Couldn't read that PDF. Choose it again and retry.");
            }
        });
    }

    private void createFromPhotos(String title, List<Uri> uris) {
        setBusy(true, "Preparing photos…");
        background.execute(() -> {
            try {
                List<byte[]> images = new ArrayList<>();
                long total = 0;
                for (Uri uri : uris) {
                    byte[] jpeg = ImageUtils.loadAsJpeg(getContentResolver(), uri, PHOTO_MAX_SIDE_PX);
                    total += jpeg.length;
                    images.add(jpeg);
                }
                if (total > MAX_UPLOAD_BYTES) {
                    failOnUi("Those photos are too large together. Use fewer photos.");
                    return;
                }
                runOnUiThread(() -> extractThenSave(title, StudySet.SOURCE_PHOTO, images, GeminiService.MIME_JPEG));
            } catch (IOException | SecurityException e) {
                failOnUi("Couldn't open one of the photos. Remove it and try again.");
            }
        });
    }

    private void extractThenSave(String title, String sourceType, List<byte[]> files, String mimeType) {
        if (isGone()) {
            return;
        }
        setBusy(true, "Gemini is reading your material. This can take up to a minute…");
        gemini.extractNotes(files, mimeType, new ResultCallback<String>() {
            @Override
            public void onSuccess(String notes) {
                if (isGone()) {
                    return;
                }
                String clean = notes.trim();
                if (clean.length() < 20) {
                    setBusy(false, null);
                    showError("Gemini couldn't find study text in that material. Try a clearer file.");
                    return;
                }
                boolean cut = clean.length() > MAX_NOTES_CHARS;
                save(title, sourceType, cut ? clean.substring(0, MAX_NOTES_CHARS) : clean, cut);
            }

            @Override
            public void onError(String message) {
                if (isGone()) {
                    return;
                }
                setBusy(false, null);
                showError(message);
            }
        });
    }

    private void save(String title, String sourceType, String notes, boolean wasShortened) {
        setBusy(true, "Saving…");
        StudySet set = new StudySet();
        set.title = title;
        set.sourceType = sourceType;
        set.notes = notes;
        repository.createSet(set, new ResultCallback<String>() {
            @Override
            public void onSuccess(String setId) {
                if (isGone()) {
                    return;
                }
                if (wasShortened) {
                    Toast.makeText(NewStudySetActivity.this,
                            "Your material was long, so only the first part was saved.", Toast.LENGTH_LONG).show();
                }
                startActivity(StudySetActivity.newIntent(NewStudySetActivity.this, setId));
                finish();
            }

            @Override
            public void onError(String message) {
                if (isGone()) {
                    return;
                }
                setBusy(false, null);
                showError(message);
            }
        });
    }

    private void failOnUi(String message) {
        runOnUiThread(() -> {
            if (isGone()) {
                return;
            }
            setBusy(false, null);
            showError(message);
        });
    }

    private void setBusy(boolean busy, String message) {
        progress.setVisibility(busy ? View.VISIBLE : View.GONE);
        status.setVisibility(busy && message != null ? View.VISIBLE : View.GONE);
        status.setText(message);
        createButton.setEnabled(!busy);
        modeToggle.setEnabled(!busy);
    }

    private static String textOf(TextInputEditText input) {
        return input.getText() == null ? "" : input.getText().toString().trim();
    }
}
