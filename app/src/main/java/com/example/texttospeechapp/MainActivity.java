package com.example.texttospeechapp;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.speech.RecognizerIntent;
import android.widget.ArrayAdapter;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.android.material.floatingactionbutton.FloatingActionButton;

import java.util.ArrayList;

public class MainActivity extends AppCompatActivity {

    private TextView txtSpeech;
    private TextView txtStatus;
    private Spinner spinnerLanguage;
    private FloatingActionButton btnSpeak;
    private GeminiBackendClient backendClient;

    private final ActivityResultLauncher<String> permissionLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.RequestPermission(),
                    granted -> {
                        if (granted) {
                            startSpeechRecognition();
                        } else {
                            txtStatus.setText(R.string.status_permission_required);
                            Toast.makeText(this, R.string.permission_denied, Toast.LENGTH_LONG).show();
                        }
                    });

    private final ActivityResultLauncher<Intent> speechLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.StartActivityForResult(),
                    result -> {
                        txtStatus.setText(R.string.status_ready);
                        if (result.getResultCode() != RESULT_OK || result.getData() == null) {
                            return;
                        }

                        ArrayList<String> results = result.getData()
                                .getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
                        if (results != null && !results.isEmpty()) {
                            answerQuestion(results.get(0));
                        }
                    });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        txtSpeech = findViewById(R.id.txtSpeech);
        txtStatus = findViewById(R.id.txtStatus);
        spinnerLanguage = findViewById(R.id.spinnerLanguage);
        btnSpeak = findViewById(R.id.btnSpeak);
        backendClient = new GeminiBackendClient(BuildConfig.BACKEND_URL);

        String[] languages = {"English", "Hindi", "Marathi"};
        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_item,
                languages);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerLanguage.setAdapter(adapter);

        btnSpeak.setOnClickListener(v -> requestPermissionAndListen());
    }

    private void requestPermissionAndListen() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED) {
            startSpeechRecognition();
        } else {
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO);
        }
    }

    private void answerQuestion(String question) {
        QuestionDomainFilter.Result filterResult = QuestionDomainFilter.classify(question);
        if (!filterResult.isAllowed()) {
            showConversation(question, getString(R.string.out_of_scope));
            txtStatus.setText(R.string.status_ready);
            return;
        }

        txtStatus.setText(R.string.status_thinking);
        btnSpeak.setEnabled(false);

        backendClient.ask(question, selectedLanguageCode(), new GeminiBackendClient.Callback() {
            @Override
            public void onSuccess(GeminiBackendClient.Answer response) {
                runOnUiThread(() -> {
                    showConversation(question, response.getAnswer());
                    txtStatus.setText(R.string.status_ready);
                    btnSpeak.setEnabled(true);
                });
            }

            @Override
            public void onError(Exception error) {
                runOnUiThread(() -> {
                    showConversation(question, getString(R.string.backend_error));
                    txtStatus.setText(R.string.status_error);
                    btnSpeak.setEnabled(true);
                });
            }
        });
    }

    private void showConversation(String question, String answer) {
        txtSpeech.setText(getString(R.string.conversation_format, question, answer));
    }

    private String selectedLanguageCode() {
        String selectedLanguage = spinnerLanguage.getSelectedItem().toString();
        switch (selectedLanguage) {
            case "Hindi":
                return "hi-IN";
            case "Marathi":
                return "mr-IN";
            default:
                return "en-IN";
        }
    }

    private void startSpeechRecognition() {
        txtStatus.setText(R.string.status_listening);

        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        intent.putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, selectedLanguageCode());
        intent.putExtra(RecognizerIntent.EXTRA_PROMPT, getString(R.string.speak_now));

        if (intent.resolveActivity(getPackageManager()) == null) {
            txtStatus.setText(R.string.status_error);
            Toast.makeText(this, R.string.speech_not_available, Toast.LENGTH_LONG).show();
            return;
        }

        speechLauncher.launch(intent);
    }

    @Override
    protected void onDestroy() {
        backendClient.close();
        super.onDestroy();
    }
}
