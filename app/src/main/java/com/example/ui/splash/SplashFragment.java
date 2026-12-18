package com.example.ui.splash;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.navigation.NavController;
import androidx.navigation.Navigation;

import com.example.R;
import com.example.data.remote.BorrowBuddyApiRepository;
import com.example.databinding.FragmentSplashBinding;

/**
 * Branded splash screen routing to Login (or Home when already signed in).
 */
public class SplashFragment extends Fragment {

    private static final long SPLASH_DELAY_MS = 1200L;

    private FragmentSplashBinding binding;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable navigateRunnable = () -> {
        if (!isAdded() || getView() == null) {
            return;
        }
        NavController navController = Navigation.findNavController(getView());
        if (navController.getCurrentDestination() != null
                && navController.getCurrentDestination().getId() == R.id.splashFragment) {
            int actionId = BorrowBuddyApiRepository.getInstance(requireContext()).getCurrentUser() != null
                    ? R.id.action_splashFragment_to_homeFragment
                    : R.id.action_splashFragment_to_loginFragment;
            navController.navigate(actionId);
        }
    };

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentSplashBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        final int basePadding = getResources().getDimensionPixelSize(R.dimen.spacing_lg);
        ViewCompat.setOnApplyWindowInsetsListener(binding.splashRoot, (v, windowInsets) -> {
            Insets insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(
                    basePadding + insets.left,
                    basePadding + insets.top,
                    basePadding + insets.right,
                    basePadding + insets.bottom
            );
            return windowInsets;
        });

        handler.postDelayed(navigateRunnable, SPLASH_DELAY_MS);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        handler.removeCallbacks(navigateRunnable);
        binding = null;
    }
}
