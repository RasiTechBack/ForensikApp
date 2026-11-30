package id.rasi.forenprint.util

import id.rasi.forenprint.ForenPrintApp
import id.rasi.forenprint.data.AppContainer
import androidx.fragment.app.Fragment

fun Fragment.appContainer(): AppContainer = (requireActivity().application as ForenPrintApp).container
