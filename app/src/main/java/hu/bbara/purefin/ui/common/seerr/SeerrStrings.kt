package hu.bbara.purefin.ui.common.seerr

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import hu.bbara.purefin.R
import hu.bbara.purefin.core.data.SeerrError
import hu.bbara.purefin.core.data.SeerrStatus

@Composable
fun seerrErrorMessage(error: SeerrError): String = stringResource(
    when (error) {
        SeerrError.NETWORK -> R.string.seerr_error_network
        SeerrError.NOT_SEERR -> R.string.seerr_error_not_seerr
        SeerrError.SIGN_IN_FAILED -> R.string.seerr_error_sign_in_failed
        SeerrError.NOT_ALLOWED -> R.string.seerr_error_not_allowed
        SeerrError.ALREADY_REQUESTED -> R.string.seerr_error_already_requested
        SeerrError.UNKNOWN -> R.string.seerr_error_unknown
    }
)

/** Label of the status, or null when the media has not been requested yet. */
@Composable
fun seerrStatusLabel(status: SeerrStatus): String? = when (status) {
    SeerrStatus.NOT_REQUESTED -> null
    SeerrStatus.REQUESTED -> stringResource(R.string.seerr_status_requested)
    SeerrStatus.PARTIALLY_AVAILABLE -> stringResource(R.string.seerr_status_partially_available)
    SeerrStatus.AVAILABLE -> stringResource(R.string.seerr_status_available)
}
