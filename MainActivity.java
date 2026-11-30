package com.videorenamer;

import android.app.Activity;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.DocumentsContract;
import android.view.View;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.videorenamer.adapter.VideoAdapter;
import com.videorenamer.model.VideoFile;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity {
    private static final int REQUEST_FOLDER = 1001;
    private Button selectFolderButton;
    private Button scanButton;
    private TextView folderInfo;
    private TextView statusText;
    private TextView countText;
    private ProgressBar progressBar;
    private VideoAdapter adapter;
    private Uri selectedFolder;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private volatile boolean isScanning = false;

    private static final Set<String> VIDEO_EXTENSIONS = new HashSet<>();
    static {
        String[] extensions = {"mp4", "mkv", "avi", "mov", "wmv", "flv", "webm",
                "m4v", "mpg", "mpeg", "3gp", "ts", "mts", "vob", "ogv"};
        for (String extension : extensions) VIDEO_EXTENSIONS.add(extension);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        selectFolderButton = findViewById(R.id.selectFolderButton);
        scanButton = findViewById(R.id.scanButton);
        folderInfo = findViewById(R.id.folderInfo);
        statusText = findViewById(R.id.statusText);
        countText = findViewById(R.id.countText);
        progressBar = findViewById(R.id.progressBar);
        RecyclerView recyclerView = findViewById(R.id.videoRecyclerView);
        adapter = new VideoAdapter();
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        recyclerView.setAdapter(adapter);
        selectFolderButton.setOnClickListener(v -> selectFolder());
        scanButton.setOnClickListener(v -> startScanning());
    }

    private void selectFolder() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                | Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        startActivityForResult(intent, REQUEST_FOLDER);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQUEST_FOLDER || resultCode != Activity.RESULT_OK || data == null) return;
        Uri uri = data.getData();
        if (uri == null) return;
        int flags = data.getFlags() & (Intent.FLAG_GRANT_READ_URI_PERMISSION
                | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
        try {
            getContentResolver().takePersistableUriPermission(uri, flags);
        } catch (SecurityException e) {
            Toast.makeText(this, "Не удалось сохранить доступ к папке", Toast.LENGTH_LONG).show();
            return;
        }
        selectedFolder = uri;
        folderInfo.setText("Выбрана папка: " + uri.getLastPathSegment());
        scanButton.setEnabled(true);
        statusText.setText("Папка готова к сканированию");
    }

    private void startScanning() {
        if (selectedFolder == null || isScanning) return;
        isScanning = true;
        scanButton.setEnabled(false);
        selectFolderButton.setEnabled(false);
        progressBar.setVisibility(View.VISIBLE);
        progressBar.setIndeterminate(true);
        statusText.setText("Сканирование...");
        countText.setText("Найдено видео: 0");
        adapter.setVideos(new ArrayList<>());

        executor.execute(() -> {
            List<VideoFile> result = new ArrayList<>();
            String error = null;
            try {
                String rootId = DocumentsContract.getTreeDocumentId(selectedFolder);
                scanDirectory(selectedFolder, rootId, result, new HashSet<>());
            } catch (Exception e) {
                error = e.getClass().getSimpleName() + ": " + e.getMessage();
            }
            final String scanError = error;
            runOnUiThread(() -> {
                adapter.setVideos(result);
                countText.setText("Найдено видео: " + result.size());
                statusText.setText(scanError == null ? "Сканирование завершено"
                        : "Сканирование завершено с предупреждением: " + scanError);
                progressBar.setVisibility(View.GONE);
                scanButton.setEnabled(true);
                selectFolderButton.setEnabled(true);
                isScanning = false;
            });
        });
    }

    private void scanDirectory(Uri treeUri, String directoryId,
                               List<VideoFile> result, Set<String> visited) {
        if (!visited.add(directoryId)) return;
        Uri childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, directoryId);
        String[] projection = {
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
                DocumentsContract.Document.COLUMN_SIZE,
                DocumentsContract.Document.COLUMN_LAST_MODIFIED
        };
        try (Cursor cursor = getContentResolver().query(childrenUri, projection, null, null, null)) {
            if (cursor == null) return;
            int idIndex = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID);
            int nameIndex = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME);
            int mimeIndex = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE);
            int sizeIndex = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE);
            int dateIndex = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED);
            while (cursor.moveToNext()) {
                String documentId = idIndex >= 0 ? cursor.getString(idIndex) : null;
                String name = nameIndex >= 0 ? cursor.getString(nameIndex) : null;
                String mime = mimeIndex >= 0 ? cursor.getString(mimeIndex) : null;
                if (documentId == null || name == null) continue;
                if (DocumentsContract.Document.MIME_TYPE_DIR.equals(mime)) {
                    scanDirectory(treeUri, documentId, result, visited);
                    continue;
                }
                if (!isVideoFile(name, mime)) continue;
                long size = sizeIndex >= 0 && !cursor.isNull(sizeIndex) ? cursor.getLong(sizeIndex) : 0;
                long modified = dateIndex >= 0 && !cursor.isNull(dateIndex) ? cursor.getLong(dateIndex) : 0;
                Uri fileUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, documentId);
                result.add(new VideoFile(fileUri, name, mime == null ? "unknown" : mime, size, modified));
                if (result.size() % 25 == 0) {
                    final int count = result.size();
                    runOnUiThread(() -> statusText.setText("Найдено видео: " + count));
                }
            }
        } catch (Exception ignored) {
            // Недоступные каталоги пропускаются; сканирование остальных продолжается.
        }
    }

    private boolean isVideoFile(String name, String mimeType) {
        String lowerName = name.toLowerCase(Locale.ROOT);
        int dot = lowerName.lastIndexOf('.');
        if (dot < 0 || dot == lowerName.length() - 1) {
            return mimeType != null && mimeType.startsWith("video/");
        }
        return VIDEO_EXTENSIONS.contains(lowerName.substring(dot + 1));
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdownNow();
    }
}
