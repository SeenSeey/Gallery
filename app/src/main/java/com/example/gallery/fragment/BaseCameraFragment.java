package com.example.gallery.fragment;

import android.annotation.SuppressLint;
import android.os.Bundle;
import android.util.Log;
import android.view.ScaleGestureDetector;
import android.view.Surface;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.camera.core.AspectRatio;
import androidx.camera.core.Camera;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.Preview;
import androidx.camera.core.ViewPort;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.constraintlayout.widget.ConstraintLayout;
import androidx.constraintlayout.widget.ConstraintSet;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.example.gallery.util.AspectRatioManager;
import com.example.gallery.util.PermissionHelper;
import com.google.common.util.concurrent.ListenableFuture;

import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public abstract class BaseCameraFragment extends Fragment {

    private static final String TAG = "BaseCameraFragment";
    
    protected ProcessCameraProvider cameraProvider;
    protected Camera camera;
    protected int lensFacing = CameraSelector.LENS_FACING_BACK;
    protected float currentZoomRatio = 1.0f;
    protected float minZoomRatio = 1.0f;
    protected float maxZoomRatio = 1.0f;
    
    protected ExecutorService cameraExecutor;
    protected ScaleGestureDetector scaleGestureDetector;
    
    protected AspectRatioManager aspectRatioManager;
    
    protected abstract String getPreferencesName();
    protected abstract PreviewView getPreviewView();
    protected abstract View getControlsLayout();
    protected abstract boolean hasRequiredPermissions();
    protected abstract void checkAndRequestPermissions();
    protected abstract void addUseCasesToGroup(@NonNull androidx.camera.core.UseCaseGroup.Builder useCaseGroupBuilder,
                                               @NonNull Preview preview);
    protected abstract void setupSpecificClickListeners();
    protected abstract void loadLatestMedia();
    
    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        cameraExecutor = Executors.newSingleThreadExecutor();
        aspectRatioManager = new AspectRatioManager(getPreferencesName());
        
        if (savedInstanceState != null) {
            aspectRatioManager.restoreFromInstanceState(savedInstanceState);
        } else {
            aspectRatioManager.restoreFromPreferences(getContext());
        }
    }
    
    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        
        setupGestureDetectors();
        setupClickListeners();
        setupAspectRatioButtons();
        loadLatestMedia();
        
        if (hasRequiredPermissions()) {
            startCamera();
        } else {
            checkAndRequestPermissions();
        }
    }
    
    @SuppressLint("ClickableViewAccessibility")
    protected void setupGestureDetectors() {
        scaleGestureDetector = new ScaleGestureDetector(requireContext(), 
            new ScaleGestureDetector.SimpleOnScaleGestureListener() {
                @Override
                public boolean onScale(@NonNull ScaleGestureDetector detector) {
                    if (camera != null) {
                        float scaleFactor = detector.getScaleFactor();
                        float newZoom = currentZoomRatio * scaleFactor;
                        
                        if (newZoom < minZoomRatio) {
                            newZoom = minZoomRatio;
                        } else if (newZoom > maxZoomRatio) {
                            newZoom = maxZoomRatio;
                        }
                        
                        camera.getCameraControl().setZoomRatio(newZoom);
                        currentZoomRatio = newZoom;
                    }
                    return true;
                }
            });

        getPreviewView().setOnTouchListener((v, event) -> {
            scaleGestureDetector.onTouchEvent(event);
            handleTouchEvent(v, event);
            return true;
        });
    }
    
    protected void handleTouchEvent(@NonNull View view, @NonNull android.view.MotionEvent event) {}
    
    protected void setupClickListeners() {
        setupSpecificClickListeners();
    }
    
    protected abstract void setupAspectRatioButtons();
    
    protected void updateAspectRatioButtonStates(android.util.Rational selectedRatio, boolean enabled) {}
    
    protected void startCamera() {
        ListenableFuture<ProcessCameraProvider> cameraProviderFuture = 
            ProcessCameraProvider.getInstance(requireContext());

        cameraProviderFuture.addListener(() -> {
            try {
                cameraProvider = cameraProviderFuture.get();
                bindCameraUseCases();
            } catch (ExecutionException | InterruptedException e) {
                Log.e(TAG, "Error initializing camera", e);
            }
        }, ContextCompat.getMainExecutor(requireContext()));
    }
    
    protected void bindCameraUseCases() {
        if (cameraProvider == null) {
            return;
        }

        cameraProvider.unbindAll();

        ViewGroup parent = (ViewGroup) getPreviewView().getParent();
        if (parent == null || parent.getWidth() == 0 || parent.getHeight() == 0) {
            getPreviewView().post(this::bindCameraUseCases);
            return;
        }

        android.util.Rational currentAspectRatio = aspectRatioManager.getCurrentAspectRatio();
        float aspectRatioValue = (float) currentAspectRatio.getNumerator() / 
                                (float) currentAspectRatio.getDenominator();
        
        int numerator, denominator;
        if (aspectRatioValue > 1.0f) {
            denominator = currentAspectRatio.getNumerator();
            numerator = currentAspectRatio.getDenominator();
        } else {
            numerator = currentAspectRatio.getNumerator();
            denominator = currentAspectRatio.getDenominator();
        }
        
        android.util.Rational viewportAspectRatio = new android.util.Rational(numerator, denominator);

        ViewPort viewPort = new ViewPort.Builder(
            viewportAspectRatio,
            Surface.ROTATION_0)
            .setScaleType(ViewPort.FILL_CENTER)
            .build();

        Preview.Builder previewBuilder = new Preview.Builder();
        Integer aspectRatio = getAspectRatioForCamera();
        if (aspectRatio != null) {
            previewBuilder.setTargetAspectRatio(aspectRatio);
        }
        Preview preview = previewBuilder.build();
        preview.setSurfaceProvider(getPreviewView().getSurfaceProvider());

        androidx.camera.core.UseCaseGroup.Builder useCaseGroupBuilder = 
            new androidx.camera.core.UseCaseGroup.Builder()
                .setViewPort(viewPort)
                .addUseCase(preview);
        
        addUseCasesToGroup(useCaseGroupBuilder, preview);
        
        androidx.camera.core.UseCaseGroup useCaseGroup = useCaseGroupBuilder.build();

        CameraSelector cameraSelector = new CameraSelector.Builder()
            .requireLensFacing(lensFacing)
            .build();

        try {
            camera = cameraProvider.bindToLifecycle(
                this,
                cameraSelector,
                useCaseGroup
            );

            if (camera != null) {
                currentZoomRatio = camera.getCameraInfo().getZoomState().getValue().getZoomRatio();
                minZoomRatio = camera.getCameraInfo().getZoomState().getValue().getMinZoomRatio();
                maxZoomRatio = camera.getCameraInfo().getZoomState().getValue().getMaxZoomRatio();

                onCameraBound();
                getPreviewView().post(this::updatePreviewViewSettings);
            }
        } catch (Exception e) {
            Log.e(TAG, "Error binding camera use cases", e);
        }
    }
    
    protected void updatePreviewViewSettings() {
        if (getPreviewView() == null) {
            return;
        }

        getPreviewView().setRotation(0);
        getPreviewView().setScaleX(1.0f);
        getPreviewView().setScaleY(1.0f);

        getPreviewView().post(this::applyAspectRatioSizing);
    }
    
    protected void applyAspectRatioSizing() {
        if (getPreviewView() == null || getControlsLayout() == null) {
            return;
        }

        ViewGroup parent = (ViewGroup) getPreviewView().getParent();
        if (parent == null || !(parent instanceof ConstraintLayout)) {
            return;
        }

        int containerWidth = parent.getWidth();
        int availableHeight = getControlsLayout().getTop();
        
        if (containerWidth == 0 || availableHeight <= 0) {
            getPreviewView().post(this::applyAspectRatioSizing);
            return;
        }
        
        ConstraintLayout constraintLayout = (ConstraintLayout) parent;
        ConstraintSet constraintSet = new ConstraintSet();
        constraintSet.clone(constraintLayout);

        android.util.Rational currentAspectRatio = aspectRatioManager.getCurrentAspectRatio();
        
        if (currentAspectRatio.equals(AspectRatioManager.getRatio16_9())) {
            apply16_9Sizing(constraintSet, containerWidth, availableHeight);
        } else {
            apply4_3Sizing(constraintSet, containerWidth, availableHeight);
        }
        
        constraintSet.applyTo(constraintLayout);
    }
    
    protected void apply16_9Sizing(@NonNull ConstraintSet constraintSet, 
                                   int containerWidth, int availableHeight) {
        float targetRatio = 9.0f / 16.0f;

        int targetWidth = containerWidth;
        int targetHeight = Math.round(containerWidth / targetRatio);

        if (targetHeight > availableHeight) {
            targetHeight = availableHeight;
            targetWidth = Math.round(availableHeight * targetRatio);
        }

        constraintSet.constrainWidth(getPreviewView().getId(), targetWidth);
        constraintSet.constrainHeight(getPreviewView().getId(), targetHeight);

        constraintSet.connect(getPreviewView().getId(), ConstraintSet.START,
            ConstraintSet.PARENT_ID, ConstraintSet.START);
        constraintSet.connect(getPreviewView().getId(), ConstraintSet.END, 
            ConstraintSet.PARENT_ID, ConstraintSet.END);
        constraintSet.connect(getPreviewView().getId(), ConstraintSet.TOP, 
            ConstraintSet.PARENT_ID, ConstraintSet.TOP);
        constraintSet.connect(getPreviewView().getId(), ConstraintSet.BOTTOM, 
            getControlsLayout().getId(), ConstraintSet.TOP);
        constraintSet.setVerticalBias(getPreviewView().getId(), 1.0f);

        getPreviewView().setScaleType(PreviewView.ScaleType.FILL_CENTER);
    }
    
    protected void apply4_3Sizing(@NonNull ConstraintSet constraintSet, 
                                 int containerWidth, int availableHeight) {
        constraintSet.constrainWidth(getPreviewView().getId(), ConstraintSet.MATCH_CONSTRAINT);
        constraintSet.constrainHeight(getPreviewView().getId(), ConstraintSet.MATCH_CONSTRAINT);

        constraintSet.connect(getPreviewView().getId(), ConstraintSet.START, 
            ConstraintSet.PARENT_ID, ConstraintSet.START);
        constraintSet.connect(getPreviewView().getId(), ConstraintSet.END, 
            ConstraintSet.PARENT_ID, ConstraintSet.END);
        constraintSet.connect(getPreviewView().getId(), ConstraintSet.TOP, 
            ConstraintSet.PARENT_ID, ConstraintSet.TOP);
        constraintSet.connect(getPreviewView().getId(), ConstraintSet.BOTTOM, 
            getControlsLayout().getId(), ConstraintSet.TOP);

        getPreviewView().setScaleType(PreviewView.ScaleType.FIT_CENTER);
    }
    
    protected Integer getAspectRatioForCamera() {
        android.util.Rational currentAspectRatio = aspectRatioManager.getCurrentAspectRatio();
        if (currentAspectRatio.equals(AspectRatioManager.getRatio4_3())) {
            return AspectRatio.RATIO_4_3;
        } else if (currentAspectRatio.equals(AspectRatioManager.getRatio16_9())) {
            return AspectRatio.RATIO_16_9;
        }
        return null;
    }
    
    protected void switchCamera() {
        lensFacing = (lensFacing == CameraSelector.LENS_FACING_BACK) 
            ? CameraSelector.LENS_FACING_FRONT 
            : CameraSelector.LENS_FACING_BACK;
        bindCameraUseCases();
    }
    
    protected void handlePermissionResult(int requestCode, @NonNull String[] permissions, 
                                         @NonNull int[] grantResults) {
        if (requestCode == PermissionHelper.PERMISSION_REQUEST_CODE_PHOTO ||
            requestCode == PermissionHelper.PERMISSION_REQUEST_CODE_VIDEO ||
            requestCode == PermissionHelper.PERMISSION_REQUEST_CODE) {

            if (PermissionHelper.hasPermanentlyDeniedPermissions(requireActivity(), 
                permissions, grantResults)) {
                showPermissionDeniedDialog();
                return;
            }

            if (hasRequiredPermissions()) {
                startCamera();
            } else {
                showPermissionRequiredMessage();
            }
        }
    }
    
    protected void showPermissionDeniedDialog() {
        android.app.AlertDialog dialog = new android.app.AlertDialog.Builder(requireContext())
            .setTitle(getString(com.example.gallery.R.string.permission_required))
            .setMessage(getString(com.example.gallery.R.string.permission_permanently_denied))
            .setPositiveButton(getString(com.example.gallery.R.string.open_settings), 
                (d, which) -> PermissionHelper.openAppSettings(requireActivity()))
            .setNegativeButton(android.R.string.cancel, null)
            .create();
        dialog.show();
    }
    
    protected abstract void showPermissionRequiredMessage();
    
    protected void onCameraBound() {}
    
    @Override
    public void onResume() {
        super.onResume();
        aspectRatioManager.restoreFromPreferences(getContext());
        loadLatestMedia();
    }
    
    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        aspectRatioManager.saveToInstanceState(outState);
    }
    
    @Override
    public void onDestroy() {
        super.onDestroy();
        if (cameraExecutor != null) {
            cameraExecutor.shutdown();
            try {
                if (!cameraExecutor.awaitTermination(1000, TimeUnit.MILLISECONDS)) {
                    cameraExecutor.shutdownNow();
                }
            } catch (InterruptedException e) {
                cameraExecutor.shutdownNow();
                Thread.currentThread().interrupt();
            }
        }
    }
}
