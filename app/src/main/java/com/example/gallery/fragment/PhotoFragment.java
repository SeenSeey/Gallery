package com.example.gallery.fragment;

import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.Surface;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.camera.core.ImageCapture;
import androidx.camera.core.ImageCaptureException;
import androidx.camera.core.Preview;
import androidx.camera.view.PreviewView;
import androidx.navigation.Navigation;

import com.example.gallery.R;
import com.example.gallery.databinding.FragmentPhotoBinding;
import com.example.gallery.repository.MediaLoader;
import com.example.gallery.repository.MediaRepository;
import com.example.gallery.util.AspectRatioManager;
import com.example.gallery.util.AnimationHelper;
import com.example.gallery.util.CameraUIHelper;
import com.example.gallery.util.FocusManager;
import com.example.gallery.util.PermissionHelper;

public class PhotoFragment extends BaseCameraFragment {
    private static final String TAG = "PhotoFragment";
    
    private FragmentPhotoBinding binding;
    private ImageCapture imageCapture;
    private FocusManager focusManager;

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentPhotoBinding.inflate(inflater, container, false);
        focusManager = new FocusManager(binding.focusIndicator, binding.previewView);
        return binding.getRoot();
    }
    
    @Override
    protected String getPreferencesName() {
        return "PhotoFragmentPrefs";
    }
    
    @Override
    protected PreviewView getPreviewView() {
        return binding.previewView;
    }
    
    @Override
    protected View getControlsLayout() {
        return binding.controlsLayout.getRoot();
    }
    
    @Override
    protected boolean hasRequiredPermissions() {
        return PermissionHelper.hasPhotoPermissions(requireActivity());
    }
    
    @Override
    protected void checkAndRequestPermissions() {
        PermissionHelper.checkAndRequestPhotoPermissions(requireActivity());
    }
    
    @Override
    protected void addUseCasesToGroup(@NonNull androidx.camera.core.UseCaseGroup.Builder useCaseGroupBuilder,
                                     @NonNull Preview preview) {
        ImageCapture.Builder imageCaptureBuilder = new ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .setTargetRotation(Surface.ROTATION_0);
        Integer aspectRatio = getAspectRatioForCamera();
        if (aspectRatio != null) {
            imageCaptureBuilder.setTargetAspectRatio(aspectRatio);
        }

        imageCapture = imageCaptureBuilder.build();
        useCaseGroupBuilder.addUseCase(imageCapture);
    }
    
    @Override
    protected void onCameraBound() {
        super.onCameraBound();
        if (focusManager != null) {
            focusManager.setCamera(camera);
        }
    }
    
    @Override
    protected void handleTouchEvent(@NonNull View view, @NonNull MotionEvent event) {
        if (!scaleGestureDetector.isInProgress() && event.getPointerCount() == 1) {
            int action = event.getAction();
            if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_UP) {
                float x = event.getX();
                float y = event.getY();

                if (x >= 0 && y >= 0 && x <= view.getWidth() && y <= view.getHeight()) {
                    if (action == MotionEvent.ACTION_DOWN && focusManager != null) {
                        focusManager.showFocusIndicator(x, y);
                    } else if (action == MotionEvent.ACTION_UP && focusManager != null) {
                        focusManager.performFocus(x, y);
                    }
                }
            }
        }
    }

    @Override
    protected void setupSpecificClickListeners() {
        binding.controlsLayout.centerButton.setBackgroundResource(R.drawable.capture_button_background);
        binding.controlsLayout.centerButton.setOnClickListener(v -> takePhoto());

        binding.controlsLayout.btnSwitchCamera.setOnClickListener(v -> switchCamera());

        binding.controlsLayout.galleryThumbnail.setOnClickListener(v -> 
            Navigation.findNavController(v).navigate(R.id.action_photoFragment_to_galleryFragment));

        CameraUIHelper.updateModeButtons(
            binding.btnModePhoto,
            binding.btnModeVideo,
            true
        );

        binding.btnModeVideo.setOnClickListener(v -> {
            Navigation.findNavController(binding.getRoot())
                .navigate(R.id.action_photoFragment_to_videoFragment);
        });
    }

    @Override
    protected void setupAspectRatioButtons() {
        updateAspectRatioButtonStates(aspectRatioManager.getCurrentAspectRatio(), true);
        
        binding.btnAspectRatio43.setOnClickListener(v -> {
            if (!aspectRatioManager.getCurrentAspectRatio().equals(AspectRatioManager.getRatio4_3())) {
                aspectRatioManager.setCurrentAspectRatio(AspectRatioManager.getRatio4_3());
                aspectRatioManager.saveToPreferences(getContext());
                updateAspectRatioButtonStates(AspectRatioManager.getRatio4_3(), true);
                bindCameraUseCases();
            }
        });
        
        binding.btnAspectRatio169.setOnClickListener(v -> {
            if (!aspectRatioManager.getCurrentAspectRatio().equals(AspectRatioManager.getRatio16_9())) {
                aspectRatioManager.setCurrentAspectRatio(AspectRatioManager.getRatio16_9());
                aspectRatioManager.saveToPreferences(getContext());
                updateAspectRatioButtonStates(AspectRatioManager.getRatio16_9(), true);
                bindCameraUseCases();
            }
        });
    }

    @Override
    protected void updateAspectRatioButtonStates(android.util.Rational selectedRatio, boolean enabled) {
        CameraUIHelper.updateAspectRatioButtonStates(
            binding.btnAspectRatio43,
            binding.btnAspectRatio169,
            selectedRatio,
            enabled
        );
    }

    private void takePhoto() {
        if (imageCapture == null) {
            return;
        }
        AnimationHelper.showFlashAnimation(binding.flashOverlay);
        ImageCapture.OutputFileOptions outputOptions = MediaRepository.createPhotoOutputOptions(
            requireContext().getContentResolver()
        );

        imageCapture.takePicture(
            outputOptions,
            cameraExecutor,
            new ImageCapture.OnImageSavedCallback() {
                @Override
                public void onImageSaved(@NonNull ImageCapture.OutputFileResults output) {
                    requireActivity().runOnUiThread(() -> {
                        Toast.makeText(requireContext(), 
                            getString(R.string.photo_saved), 
                            Toast.LENGTH_SHORT).show();
                        loadLatestMedia();
                    });
                }

                @Override
                public void onError(@NonNull ImageCaptureException exception) {
                    Log.e(TAG, "Error saving photo", exception);
                    requireActivity().runOnUiThread(() -> {
                        Toast.makeText(requireContext(), 
                            getString(R.string.error_saving_photo), 
                            Toast.LENGTH_SHORT).show();
                    });
                }
            }
        );
    }

    @Override
    protected void loadLatestMedia() {
        MediaLoader.loadLatestPhotoIntoView(this, binding.controlsLayout.galleryThumbnail);
    }
    
    @Override
    protected void showPermissionRequiredMessage() {
        Toast.makeText(requireContext(), 
            getString(R.string.camera_permission_required), 
            Toast.LENGTH_LONG).show();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        handlePermissionResult(requestCode, permissions, grantResults);
    }

    @Override
    public void onResume() {
        super.onResume();
        if (binding != null) {
            updateAspectRatioButtonStates(aspectRatioManager.getCurrentAspectRatio(), true);
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (focusManager != null) {
            focusManager.cleanup();
            focusManager = null;
        }
        binding = null;
    }
}
