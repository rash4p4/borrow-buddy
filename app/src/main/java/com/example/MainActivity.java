package com.example;

import android.os.Bundle;
import android.view.View;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;
import androidx.navigation.ui.AppBarConfiguration;
import androidx.navigation.ui.NavigationUI;

import com.example.databinding.ActivityMainBinding;

import java.util.HashSet;
import java.util.Set;

/**
 * Single-activity host for Borrow Buddy using Jetpack Navigation and Material Components.
 */
public class MainActivity extends AppCompatActivity {

    private ActivityMainBinding binding;
    private NavController navController;
    private AppBarConfiguration appBarConfiguration;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);

        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        setupWindowInsets();
        setupNavigation();
    }

    private void setupWindowInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.appBarLayout, (view, windowInsets) -> {
            Insets insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
            view.setPadding(insets.left, insets.top, insets.right, 0);
            return windowInsets;
        });

        ViewCompat.setOnApplyWindowInsetsListener(binding.bottomNavigation, (view, windowInsets) -> {
            Insets insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
            view.setPadding(insets.left, 0, insets.right, insets.bottom);
            return windowInsets;
        });

        ViewCompat.setOnApplyWindowInsetsListener(binding.navHostFragment, (view, windowInsets) -> {
            Insets insets = windowInsets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            boolean bottomNavVisible = binding.bottomNavigation.getVisibility() == View.VISIBLE;
            view.setPadding(0, 0, 0, bottomNavVisible ? 0 : insets.bottom);
            return windowInsets;
        });
    }

    private void setupNavigation() {
        setSupportActionBar(binding.topAppBar);

        NavHostFragment navHostFragment = (NavHostFragment) getSupportFragmentManager()
                .findFragmentById(R.id.nav_host_fragment);
        if (navHostFragment == null) {
            return;
        }
        navController = navHostFragment.getNavController();

        Set<Integer> topLevelDestinations = new HashSet<>();
        topLevelDestinations.add(R.id.homeFragment);
        topLevelDestinations.add(R.id.browseFragment);
        topLevelDestinations.add(R.id.requestsFragment);
        topLevelDestinations.add(R.id.profileFragment);

        appBarConfiguration = new AppBarConfiguration.Builder(topLevelDestinations).build();
        NavigationUI.setupActionBarWithNavController(this, navController, appBarConfiguration);
        NavigationUI.setupWithNavController(binding.bottomNavigation, navController);

        navController.addOnDestinationChangedListener((controller, destination, arguments) -> {
            int destId = destination.getId();
            boolean isAuthOrSplash = destId == R.id.splashFragment
                    || destId == R.id.loginFragment
                    || destId == R.id.registerFragment;
            boolean isTopLevelTab = topLevelDestinations.contains(destId);

            binding.appBarLayout.setVisibility(isAuthOrSplash ? View.GONE : View.VISIBLE);
            binding.bottomNavigation.setVisibility(isTopLevelTab ? View.VISIBLE : View.GONE);
            ViewCompat.requestApplyInsets(binding.navHostFragment);
        });
    }

    @Override
    public boolean onSupportNavigateUp() {
        return (navController != null && appBarConfiguration != null
                && NavigationUI.navigateUp(navController, appBarConfiguration))
                || super.onSupportNavigateUp();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        binding = null;
    }
}
