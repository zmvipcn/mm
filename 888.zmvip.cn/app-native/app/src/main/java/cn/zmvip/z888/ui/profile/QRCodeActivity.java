package cn.zmvip.z888.ui.profile;

import android.graphics.Bitmap;
import android.os.Bundle;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.MultiFormatWriter;
import com.google.zxing.common.BitMatrix;

import java.util.HashMap;
import java.util.Map;

import cn.zmvip.z888.BaseActivity;
import cn.zmvip.z888.R;
import cn.zmvip.z888.utils.PreferenceManager;

public class QRCodeActivity extends BaseActivity {
    
    private ImageView ivQRCode;
    private TextView tvUserId;
    private TextView tvUsername;
    
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_qrcode);
        
        initViews();
        setupNavigation();
        generateQRCode();
    }
    
    private void initViews() {
        ivQRCode = findViewById(R.id.ivQRCode);
        tvUserId = findViewById(R.id.tvUserId);
        tvUsername = findViewById(R.id.tvUsername);
    }
    
    private void setupNavigation() {
        ImageView ivBack = findViewById(R.id.ivBack);
        if (ivBack != null) {
            ivBack.setOnClickListener(v -> finish());
        }
    }
    
    private void generateQRCode() {
        int userId = PreferenceManager.getUserId();
        String username = PreferenceManager.getUsername();
        
        if (userId == 0) {
            Toast.makeText(this, "用户信息未找到", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        
        tvUserId.setText("ID: " + userId);
        tvUsername.setText(username);
        
        try {
            String qrContent = "user:" + userId;
            Bitmap qrBitmap = createQRCode(qrContent, 500, 500);
            
            if (qrBitmap != null) {
                ivQRCode.setImageBitmap(qrBitmap);
            } else {
                Toast.makeText(this, "生成二维码失败", Toast.LENGTH_SHORT).show();
            }
        } catch (Exception e) {
            Toast.makeText(this, "生成二维码失败: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            e.printStackTrace();
        }
    }
    
    private Bitmap createQRCode(String content, int width, int height) {
        try {
            Map<EncodeHintType, Object> hints = new HashMap<>();
            hints.put(EncodeHintType.CHARACTER_SET, "UTF-8");
            
            BitMatrix matrix = new MultiFormatWriter().encode(
                content,
                BarcodeFormat.QR_CODE,
                width,
                height,
                hints
            );
            
            int[] pixels = new int[width * height];
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    if (matrix.get(x, y)) {
                        pixels[y * width + x] = 0xFF000000;
                    } else {
                        pixels[y * width + x] = 0xFFFFFFFF;
                    }
                }
            }
            
            Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
            bitmap.setPixels(pixels, 0, width, 0, 0, width, height);
            return bitmap;
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }
}
