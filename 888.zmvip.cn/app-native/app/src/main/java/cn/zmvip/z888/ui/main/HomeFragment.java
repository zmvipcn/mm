package cn.zmvip.z888.ui.main;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.viewpager2.adapter.FragmentStateAdapter;

import com.google.android.material.tabs.TabLayout;
import com.google.android.material.tabs.TabLayoutMediator;

import cn.zmvip.z888.R;
import cn.zmvip.z888.ui.home.HomeFundFragment;
import cn.zmvip.z888.ui.home.HomeHoldingsFragment;
import cn.zmvip.z888.ui.home.HomeMineFragment;
import cn.zmvip.z888.utils.PreferenceManager;

public class HomeFragment extends Fragment {
    
    private androidx.viewpager2.widget.ViewPager2 viewPager;
    private FragmentStateAdapter viewPagerAdapter;
    private HomeMineFragment homeMineFragment;
    private HomeHoldingsFragment homeHoldingsFragment;
    private HomeFundFragment homeFundFragment;
    
    public interface OnViewPagerReadyListener {
        void onViewPagerReady(androidx.viewpager2.widget.ViewPager2 viewPager);
    }
    
    private OnViewPagerReadyListener listener;
    
    public void setOnViewPagerReadyListener(OnViewPagerReadyListener listener) {
        this.listener = listener;
    }
    
    public void refreshHoldings() {
        if (homeHoldingsFragment != null) {
            homeHoldingsFragment.refreshData();
        }
    }

    public void refreshData() {
        try {
            if (viewPager != null) {
                int currentPosition = viewPager.getCurrentItem();
                if (currentPosition == 0 && homeMineFragment != null) {
                    homeMineFragment.refreshData();
                } else if (currentPosition == 1 && homeHoldingsFragment != null) {
                    homeHoldingsFragment.refreshData();
                } else if (currentPosition == 2 && homeFundFragment != null) {
                    homeFundFragment.refreshData();
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    
    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        try {
            return inflater.inflate(R.layout.fragment_home, container, false);
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }
    
    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        try {
            android.util.Log.d("HomeFragment", "HomeFragment onViewCreated开始");
            viewPager = view.findViewById(R.id.viewPager);
            android.util.Log.d("HomeFragment", "viewPager初始化: " + (viewPager != null));
            
            setupViewPager();
            
            if (listener != null && viewPager != null) {
                android.util.Log.d("HomeFragment", "通知ViewPager准备就绪");
                listener.onViewPagerReady(viewPager);
            }
            android.util.Log.d("HomeFragment", "HomeFragment onViewCreated完成");
        } catch (Exception e) {
            android.util.Log.e("HomeFragment", "HomeFragment初始化异常", e);
            e.printStackTrace();
        }
    }
    
    private void setupViewPager() {
        try {
            android.util.Log.d("HomeFragment", "开始设置ViewPager...");
            homeMineFragment = new HomeMineFragment();
            homeHoldingsFragment = new HomeHoldingsFragment();
            homeFundFragment = new HomeFundFragment();
            
            viewPagerAdapter = new FragmentStateAdapter(getChildFragmentManager(), getLifecycle()) {
                @NonNull
                @Override
                public Fragment createFragment(int position) {
                    try {
                        android.util.Log.d("HomeFragment", "创建Fragment: " + position);
                        if (position == 0) {
                            return homeMineFragment;
                        }
                        if (position == 1) {
                            return homeHoldingsFragment;
                        }
                        return homeFundFragment;
                    } catch (Exception e) {
                        android.util.Log.e("HomeFragment", "创建Fragment失败", e);
                        // 如果创建失败，返回一个空的Fragment
                        return new Fragment();
                    }
                }
                
                @Override
                public int getItemCount() {
                    return 3;
                }
            };
            
            if (viewPager != null) {
                viewPager.setAdapter(viewPagerAdapter);
                android.util.Log.d("HomeFragment", "ViewPager适配器设置完成");
                
                String homeTab = PreferenceManager.getHomeTab();
                int initialPosition = 0;
                if ("holdings".equals(homeTab)) {
                    initialPosition = 1;
                } else if ("fund".equals(homeTab)) {
                    initialPosition = 2;
                }
                viewPager.setCurrentItem(initialPosition, false);
                android.util.Log.d("HomeFragment", "ViewPager初始位置: " + initialPosition);
            }
        } catch (Exception e) {
            android.util.Log.e("HomeFragment", "setupViewPager异常", e);
            e.printStackTrace();
        }
    }
}
