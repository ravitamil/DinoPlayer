package com.brouken.player;

import android.app.Dialog;
import android.content.DialogInterface;
import android.os.Bundle;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;

/**
 * Base BottomSheetDialogFragment applying consistent M3 styling, cutout-safe edge-to-edge
 * window configuration, centered landscape max-width, and optional dismiss callback.
 */
public abstract class AppBottomSheetDialogFragment extends BottomSheetDialogFragment {

    @Nullable
    private Runnable onDismissCallback;

    public void setOnDismissCallback(@Nullable Runnable callback) {
        this.onDismissCallback = callback;
    }

    @Override
    public int getTheme() {
        return R.style.ThemeOverlay_App_BottomSheetDialog;
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        BottomSheetDialog dialog = (BottomSheetDialog) super.onCreateDialog(savedInstanceState);
        AppBottomSheetHelper.prepareWindow(dialog);
        return dialog;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        Dialog dialog = getDialog();
        if (dialog instanceof BottomSheetDialog) {
            AppBottomSheetHelper.attach((BottomSheetDialog) dialog, view, getActivity() instanceof PlayerActivity);
        }
    }

    @Override
    public void onDismiss(@NonNull DialogInterface dialog) {
        super.onDismiss(dialog);
        if (onDismissCallback != null) {
            onDismissCallback.run();
        }
    }
}
