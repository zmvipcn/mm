package cn.zmvip.z888.ui.profile;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.bumptech.glide.Glide;

import cn.zmvip.z888.R;
import cn.zmvip.z888.api.ApiConfig;
import cn.zmvip.z888.ui.profile.QrLoginScannerActivity;
import cn.zmvip.z888.utils.CacheUtils;
import cn.zmvip.z888.utils.PreferenceManager;

public class ProfileFragment extends Fragment {
    
    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = null;
        try {
            view = inflater.inflate(R.layout.fragment_profile, container, false);
            initViews(view);
        } catch (Exception e) {
            e.printStackTrace();
        }
        
        return view != null ? view : inflater.inflate(R.layout.fragment_profile_simple, container, false);
    }
    
    private void initViews(View view) {
        try {
            if (view == null) return;
            
            ImageView ivAvatar = view.findViewById(R.id.ivAvatar);
            TextView tvUsername = view.findViewById(R.id.tvUsername);
            TextView tvUserId = view.findViewById(R.id.tvUserId);
            LinearLayout userCard = view.findViewById(R.id.userCard);
            
            if (tvUsername != null) {
                String username = PreferenceManager.getUsername();
                tvUsername.setText(username != null ? username : "");
            }
            
            if (tvUserId != null) {
                tvUserId.setText("ID: " + PreferenceManager.getUserId());
            }
            
            if (ivAvatar != null && getContext() != null) {
                String avatar = PreferenceManager.getAvatar();
                if (avatar != null && !avatar.isEmpty()) {
                    String avatarUrl;
                    if (avatar.startsWith("http")) {
                        avatarUrl = avatar;
                    } else {
                        avatarUrl = ApiConfig.BASE_URL + avatar;
                    }
                    Glide.with(this)
                            .load(avatarUrl)
                            .placeholder(R.mipmap.ic_launcher_round)
                            .error(R.mipmap.ic_launcher_round)
                            .centerCrop()
                            .into(ivAvatar);
                }
            }
            
            if (userCard != null) {
                userCard.setOnClickListener(v -> {
                    try {
                        if (getActivity() != null) {
                            startActivity(new Intent(getActivity(), ProfileActivity.class));
                        }
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                });
            }
            
            LinearLayout cardMyQRCode = view.findViewById(R.id.cardMyQRCode);
            if (cardMyQRCode != null) {
                cardMyQRCode.setOnClickListener(v -> {
                    try {
                        if (getActivity() != null) {
                            startActivity(new Intent(getActivity(), QRCodeActivity.class));
                        }
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                });
            }
            
            LinearLayout cardSettings = view.findViewById(R.id.cardSettings);
            if (cardSettings != null) {
                cardSettings.setOnClickListener(v -> {
                    try {
                        if (getActivity() != null) {
                            startActivity(new Intent(getActivity(), SettingsNewActivity.class));
                        }
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                });
            }
            
            LinearLayout cardFeedback = view.findViewById(R.id.cardFeedback);
            if (cardFeedback != null) {
                cardFeedback.setOnClickListener(v -> {
                    try {
                        if (getActivity() != null) {
                            startActivity(new Intent(getActivity(), FeedbackActivity.class));
                        }
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                });
            }
            

            
            LinearLayout cardCheckUpdate = view.findViewById(R.id.cardCheckUpdate);
            if (cardCheckUpdate != null) {
                cardCheckUpdate.setOnClickListener(v -> {
                    try {
                        if (getActivity() != null) {
                            startActivity(new Intent(getActivity(), AboutActivity.class));
                        }
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                });
            }
            
            LinearLayout cardClearCache = view.findViewById(R.id.cardClearCache);
            if (cardClearCache != null) {
                cardClearCache.setOnClickListener(v -> {
                    try {
                        if (getActivity() != null) {
                            String cacheSize = CacheUtils.getTotalCacheSize();
                            new androidx.appcompat.app.AlertDialog.Builder(getActivity())
                                    .setTitle("清理缓存")
                                    .setMessage("当前缓存 " + cacheSize + "，确定清理吗？")
                                    .setPositiveButton("清理", (dialog, which) -> {
                                        CacheUtils.clearAllCache();
                                        Toast.makeText(getActivity(), "缓存已清理", Toast.LENGTH_SHORT).show();
                                    })
                                    .setNegativeButton("取消", null)
                                    .show();
                        }
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                });
            }

            LinearLayout cardDonate = view.findViewById(R.id.cardDonate);
            if (cardDonate != null) {
                cardDonate.setOnClickListener(v -> {
                    try {
                        android.content.Context ctx = getActivity();
                        if (ctx != null) {
                            startActivity(new Intent(ctx, DonateActivity.class));
                        }
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                });
            }
            
            LinearLayout cardAdmin = view.findViewById(R.id.cardAdmin);
            
            if (cardAdmin != null && PreferenceManager.isAdmin()) {
                cardAdmin.setVisibility(View.VISIBLE);
                cardAdmin.setOnClickListener(v -> {
                    try {
                        if (getActivity() != null) {
                            Intent intent = new Intent(getActivity(), cn.zmvip.z888.ui.main.WebViewActivity.class);
                            intent.putExtra("url", "https://888.zmvip.cn/admin");
                            intent.putExtra("title", "管理后台");
                            startActivity(intent);
                        }
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                });
            } else if (cardAdmin != null) {
                cardAdmin.setVisibility(View.GONE);
            }
            
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
