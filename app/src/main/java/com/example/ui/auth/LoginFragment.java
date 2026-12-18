package com.example.ui.auth;

import android.os.Bundle;
import android.util.Patterns;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;

import com.example.R;
import com.example.data.remote.ApiClient;
import com.example.data.remote.BorrowBuddyApiRepository;
import com.example.databinding.FragmentLoginBinding;
import com.example.model.User;
import com.example.ui.common.ServerSettingsDialog;

/**
 * Login screen authenticating against the Tomcat REST API (or local SQLite when offline mode is enabled).
 */
public class LoginFragment extends Fragment {

    private FragmentLoginBinding binding;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentLoginBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        final int basePadding = getResources().getDimensionPixelSize(R.dimen.spacing_lg);
        ViewCompat.setOnApplyWindowInsetsListener(binding.loginRoot, (v, windowInsets) -> {
            Insets insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(
                    basePadding + insets.left,
                    basePadding + insets.top,
                    basePadding + insets.right,
                    basePadding + insets.bottom
            );
            return windowInsets;
        });

        binding.btnLogin.setOnClickListener(v -> attemptLogin(v));
        binding.btnGoRegister.setOnClickListener(v ->
                Navigation.findNavController(v).navigate(R.id.action_loginFragment_to_registerFragment));
        binding.btnLoginServerSettings.setOnClickListener(v ->
                ServerSettingsDialog.show(requireContext()));
    }

    private void attemptLogin(View view) {
        binding.tilLoginEmail.setError(null);
        binding.tilLoginPassword.setError(null);
        binding.tvLoginError.setVisibility(View.GONE);

        String email = binding.etLoginEmail.getText() != null
                ? binding.etLoginEmail.getText().toString().trim() : "";
        String password = binding.etLoginPassword.getText() != null
                ? binding.etLoginPassword.getText().toString() : "";

        boolean valid = true;
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            binding.tilLoginEmail.setError(getString(R.string.error_email_required));
            valid = false;
        }
        if (password.length() < 6) {
            binding.tilLoginPassword.setError(getString(R.string.error_password_length));
            valid = false;
        }
        if (!valid) {
            return;
        }

        binding.btnLogin.setEnabled(false);
        BorrowBuddyApiRepository.getInstance(requireContext()).login(
                email,
                password,
                new ApiClient.ApiCallback<User>() {
                    @Override
                    public void onSuccess(User result) {
                        if (!isAdded() || binding == null) {
                            return;
                        }
                        binding.btnLogin.setEnabled(true);
                        Navigation.findNavController(view).navigate(R.id.action_loginFragment_to_homeFragment);
                    }

                    @Override
                    public void onError(String message) {
                        if (!isAdded() || binding == null) {
                            return;
                        }
                        binding.btnLogin.setEnabled(true);
                        binding.tvLoginError.setText(message);
                        binding.tvLoginError.setVisibility(View.VISIBLE);
                    }
                }
        );
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
