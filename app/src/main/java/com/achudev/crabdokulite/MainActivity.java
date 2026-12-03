package com.achudev.crabdokulite;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.achudev.crabdokulite.models.PromotionAppModel;
import com.achudev.crabdokulite.util.GameUtil;

import java.util.List;

public class MainActivity extends AppCompatActivity {

    private CountDownTimer countDownTimer;

    ProgressBar countdownProgressBar;

    private long gameTimeLeftInMillis = 10 * 1000;

    private PromotionAppModel currentPromotion;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_main);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        countdownProgressBar = findViewById(R.id.progressBar);
        countdownProgressBar.setMax(10);
        countdownProgressBar.setProgress(10);

        loadPromotion();

        findViewById(R.id.image_sally).setOnClickListener(v -> getOtherApp());
        findViewById(R.id.buttonGetOtherApp).setOnClickListener(v -> getOtherApp());
        findViewById(R.id.buttonSkip).setOnClickListener(v -> startGameApp());
    }

    private void loadPromotion() {
        List<PromotionAppModel> promotions = GameUtil.getPromotions(this);
        if (!promotions.isEmpty()) {
            currentPromotion = promotions.get(GameUtil.getRandomInt(promotions.size()));

            ((TextView) findViewById(R.id.textView)).setText(currentPromotion.getInfoText());
            ((Button) findViewById(R.id.buttonGetOtherApp)).setText(currentPromotion.getButtonText());

            int imageResId = getResources().getIdentifier(currentPromotion.getImageDrawableName(), "drawable", getPackageName());
            if (imageResId != 0) {
                ((ImageView) findViewById(R.id.image_sally)).setImageResource(imageResId);
            }
            else {
                // All promoted apps are already installed! Skip promotion screen immediately.
                startGameApp();
            }
        }
    }

    private void startCountdownTimer() {

        countDownTimer = new CountDownTimer(gameTimeLeftInMillis, 1000) {
            @Override
            public void onTick(long millisUntilFinished) {
                gameTimeLeftInMillis = millisUntilFinished;
                int progress = (int) (gameTimeLeftInMillis / 1000);
                countdownProgressBar.setProgress(progress);
            }

            @Override
            public void onFinish() {
                startGameApp();
            }
        }.start();
    }

    private void getOtherApp() {
        if (currentPromotion == null) return;

        String packageName = currentPromotion.getPackageName();
        try {
            // Attempt to open the app page within the Play Store app itself
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setData(Uri.parse("market://details?id=" + packageName));
            startActivity(intent);
        } catch (ActivityNotFoundException e) {
            // If the Play Store app is not installed, open the app page in a web browser
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setData(Uri.parse("https://play.google.com/store/apps/details?id=" + packageName));
            startActivity(intent);
        }
    }

    private void startGameApp() {
        Intent startIntent = new Intent();
        startIntent.setClass(MainActivity.this, StartActivity.class);
        startActivity(startIntent);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) { // API 34+
            overrideActivityTransition(Activity.OVERRIDE_TRANSITION_OPEN, R.anim.right_in, R.anim.left_out);
        } else {
            overridePendingTransition(R.anim.right_in, R.anim.left_out);
        }
        finish();
    }

    @Override
    protected void onResume() {
        super.onResume();
        startCountdownTimer();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (countDownTimer != null) {
            countDownTimer.cancel();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (countDownTimer != null) {
            countDownTimer.cancel();
        }
    }
}