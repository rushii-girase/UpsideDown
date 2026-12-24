package app.upsidedown.rotation.theme

import android.content.Context
import androidx.appcompat.app.AlertDialog
import app.upsidedown.rotation.R
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.shape.MaterialShapeDrawable

object InstrumentDialogHelper {
    fun builder(context: Context): AlertDialog.Builder = when {
        AppThemeManager.isPocket(context) -> {
            object : MaterialAlertDialogBuilder(context, R.style.InstrumentDialogTheme) {
                override fun create(): AlertDialog {
                    (background as? MaterialShapeDrawable)?.apply {
                        setStroke(
                            context.resources.displayMetrics.density * 1f,
                            AppThemeManager.resolveColor(context, R.attr.udOutlineStrong)
                        )
                    }
                    return super.create().apply {
                        window?.setDimAmount(0.8f)
                    }
                }
            }
        }

        AppThemeManager.isExpressive(context) -> {
            object : MaterialAlertDialogBuilder(context, R.style.ExpressiveDialogTheme) {
                override fun create(): AlertDialog {
                    (background as? MaterialShapeDrawable)?.apply {
                        setStroke(0f, 0)
                    }
                    return super.create().apply {
                        window?.setDimAmount(0.6f)
                    }
                }
            }
        }

        else -> AlertDialog.Builder(context)
    }
}
