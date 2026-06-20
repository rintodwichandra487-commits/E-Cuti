package com.example.e_cuti;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.cardview.widget.CardView;

public class BantuanActivity extends AppCompatActivity {

    private ImageButton btnBack;
    private LinearLayout btnEmail;

    // FAQ cards & ikon expand
    private CardView faqCard1, faqCard2, faqCard3, faqCard4;
    private TextView tvFaq1, tvFaq2, tvFaq3, tvFaq4;
    private ImageView icExpand1, icExpand2, icExpand3, icExpand4;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_bantuan);

        // Hubungkan komponen
        btnBack   = findViewById(R.id.btnBack);
        btnEmail  = findViewById(R.id.btnEmail);

        faqCard1  = findViewById(R.id.faqCard1);
        faqCard2  = findViewById(R.id.faqCard2);
        faqCard3  = findViewById(R.id.faqCard3);
        faqCard4  = findViewById(R.id.faqCard4);

        tvFaq1    = findViewById(R.id.tvFaq1);
        tvFaq2    = findViewById(R.id.tvFaq2);
        tvFaq3    = findViewById(R.id.tvFaq3);
        tvFaq4    = findViewById(R.id.tvFaq4);

        icExpand1 = findViewById(R.id.icExpand1);
        icExpand2 = findViewById(R.id.icExpand2);
        icExpand3 = findViewById(R.id.icExpand3);
        icExpand4 = findViewById(R.id.icExpand4);

        btnBack.setOnClickListener(v -> {
            finish();
            overridePendingTransition(R.anim.slide_in_left, R.anim.slide_out_right);
        });

        // Setup klik FAQ accordion
        setupFaqToggle(faqCard1, tvFaq1, icExpand1);
        setupFaqToggle(faqCard2, tvFaq2, icExpand2);
        setupFaqToggle(faqCard3, tvFaq3, icExpand3);
        setupFaqToggle(faqCard4, tvFaq4, icExpand4);

        // Tombol email - buka email app
        btnEmail.setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_SENDTO);
            intent.setData(Uri.parse("mailto:admin.ecuti@polsri.ac.id"));
            intent.putExtra(Intent.EXTRA_SUBJECT, "Bantuan E-Cuti MI Polsri");
            startActivity(Intent.createChooser(intent, "Kirim Email"));
        });
    }

    private void setupFaqToggle(CardView card, TextView tvAnswer, ImageView icExpand) {
        card.setOnClickListener(v -> {
            boolean isVisible = tvAnswer.getVisibility() == View.VISIBLE;
            if (isVisible) {
                // Tutup / collapse
                tvAnswer.setVisibility(View.GONE);
                icExpand.animate().rotation(0f).setDuration(200).start();
            } else {
                // Buka / expand
                tvAnswer.setVisibility(View.VISIBLE);
                icExpand.animate().rotation(180f).setDuration(200).start();
            }
        });
    }
}
