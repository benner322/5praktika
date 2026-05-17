package com.example.a5praktika;

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.widget.Button;
import android.widget.EditText;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

public class MainActivity extends AppCompatActivity {

    private EditText etFileName, etFileContent;
    private TextView tvDisplay;
    private RadioGroup rgStorageType;
    private RadioButton rbInternal;

    private static final int PERMISSION_REQUEST_CODE = 101;

    private static final String KEY_FILE_NAME = "file_name";
    private static final String KEY_CONTENT = "content";
    private static final String KEY_DISPLAY = "display";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        etFileName = findViewById(R.id.etFileName);
        etFileContent = findViewById(R.id.etFileContent);
        tvDisplay = findViewById(R.id.tvDisplay);
        rgStorageType = findViewById(R.id.rgStorageType);
        rbInternal = findViewById(R.id.rbInternal);

        Button btnCreate = findViewById(R.id.btnCreate);
        Button btnAppend = findViewById(R.id.btnAppend);
        Button btnRead = findViewById(R.id.btnRead);
        Button btnDelete = findViewById(R.id.btnDelete);

        btnCreate.setOnClickListener(v -> performAction(StorageAction.CREATE));
        btnAppend.setOnClickListener(v -> performAction(StorageAction.APPEND));
        btnRead.setOnClickListener(v -> performAction(StorageAction.READ));
        btnDelete.setOnClickListener(v -> showDeleteConfirmationDialog());
    }

    private enum StorageAction { CREATE, APPEND, READ, DELETE }

    private void performAction(StorageAction action) {
        String fileName = etFileName.getText().toString().trim();
        String content = etFileContent.getText().toString();

        if (fileName.isEmpty()) {
            etFileName.setError("Введите имя файла");
            return;
        }

        if (rbInternal.isChecked()) {
            executeInternal(action, fileName, content);
        } else {
            if (hasStoragePermission()) {
                executeExternal(action, fileName, content);
            } else {
                requestStoragePermission();
            }
        }
    }

    private void executeInternal(StorageAction action, String fileName, String content) {
        try {
            switch (action) {
                case CREATE:
                    saveInternal(fileName, content, false);
                    break;
                case APPEND:
                    saveInternal(fileName, content, true);
                    break;
                case READ:
                    readInternal(fileName);
                    break;
                case DELETE:
                    deleteInternal(fileName);
                    break;
            }
        } catch (Exception e) {
            showToast("Ошибка (внутр.): " + e.getMessage());
        }
    }

    private void saveInternal(String fileName, String content, boolean append) throws Exception {
        int mode = append ? MODE_APPEND : MODE_PRIVATE;
        try (FileOutputStream fos = openFileOutput(fileName, mode)) {
            fos.write(content.getBytes(StandardCharsets.UTF_8));
            showToast(append ? "Текст добавлен в конец" : "Файл успешно создан");
        }
    }

    private void readInternal(String fileName) throws Exception {
        File file = new File(getFilesDir(), fileName);
        if (!file.exists()) {
            showToast("Файл не существует");
            return;
        }

        try (FileInputStream fis = openFileInput(fileName);
             BufferedReader reader = new BufferedReader(new InputStreamReader(fis))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line).append("\n");
            }
            tvDisplay.setText(sb.toString().trim());
            showToast("Файл прочитан");
        }
    }

    private void deleteInternal(String fileName) {
        if (deleteFile(fileName)) {
            tvDisplay.setText("");
            showToast("Файл удален");
        } else {
            showToast("Файл не найден");
        }
    }

    private void executeExternal(StorageAction action, String fileName, String content) {
        File dir = getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS);
        if (dir == null) {
            showToast("Внешнее хранилище недоступно");
            return;
        }
        
        File file = new File(dir, fileName);

        try {
            switch (action) {
                case CREATE:
                    saveExternal(file, content, false);
                    break;
                case APPEND:
                    saveExternal(file, content, true);
                    break;
                case READ:
                    readExternal(file);
                    break;
                case DELETE:
                    deleteExternal(file);
                    break;
            }
        } catch (Exception e) {
            showToast("Ошибка (внеш.): " + e.getMessage());
        }
    }

    private void saveExternal(File file, String content, boolean append) throws Exception {
        try (FileOutputStream fos = new FileOutputStream(file, append)) {
            fos.write(content.getBytes(StandardCharsets.UTF_8));
            showToast(append ? "Дописано во внешнее хранилище" : "Создано во внешнем хранилище");
        }
    }

    private void readExternal(File file) throws Exception {
        if (!file.exists()) {
            showToast("Файл не найден во внешнем хранилище");
            return;
        }

        try (FileInputStream fis = new FileInputStream(file);
             BufferedReader reader = new BufferedReader(new InputStreamReader(fis))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line).append("\n");
            }
            tvDisplay.setText(sb.toString().trim());
            showToast("Файл прочитан из внешнего хранилища");
        }
    }

    private void deleteExternal(File file) {
        if (file.exists() && file.delete()) {
            tvDisplay.setText("");
            showToast("Файл удален из внешнего хранилища");
        } else {
            showToast("Не удалось удалить файл");
        }
    }

    private boolean hasStoragePermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            return true;
        }
        return ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE) 
                == PackageManager.PERMISSION_GRANTED;
    }

    private void requestStoragePermission() {
        ActivityCompat.requestPermissions(this, 
                new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE}, PERMISSION_REQUEST_CODE);
    }

    private void showDeleteConfirmationDialog() {
        new AlertDialog.Builder(this)
                .setTitle("Подтверждение")
                .setMessage("Вы действительно хотите удалить файл?")
                .setPositiveButton("Да", (dialog, which) -> performAction(StorageAction.DELETE))
                .setNegativeButton("Нет", null)
                .show();
    }

    private void showToast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(KEY_FILE_NAME, etFileName.getText().toString());
        outState.putString(KEY_CONTENT, etFileContent.getText().toString());
        outState.putString(KEY_DISPLAY, tvDisplay.getText().toString());
    }

    @Override
    protected void onRestoreInstanceState(@NonNull Bundle savedInstanceState) {
        super.onRestoreInstanceState(savedInstanceState);
        etFileName.setText(savedInstanceState.getString(KEY_FILE_NAME));
        etFileContent.setText(savedInstanceState.getString(KEY_CONTENT));
        tvDisplay.setText(savedInstanceState.getString(KEY_DISPLAY));
    }
}
