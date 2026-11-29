package id.rasi.forenprint.ui.capture

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import id.rasi.forenprint.R
import id.rasi.forenprint.data.model.EngineResult
import id.rasi.forenprint.data.model.FingerPosition
import id.rasi.forenprint.data.model.QualityState
import id.rasi.forenprint.databinding.FragmentCaptureBinding
import id.rasi.forenprint.util.appContainer
import kotlinx.coroutines.launch
import java.io.File

class CaptureFragment : Fragment() {
    private var _binding: FragmentCaptureBinding? = null
    private val binding get() = _binding!!
    private var activeSlot = "A"
    private var pendingBytes: ByteArray? = null
    private var pendingTemp: File? = null
    private var imageCapture: androidx.camera.core.ImageCapture? = null

    private val permissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startCamera() else {
            binding.txtCaptureStatus.setText(R.string.capture_permission_denied)
        }
    }

    private val pickerLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@registerForActivityResult
        viewLifecycleOwner.lifecycleScope.launch {
            val bytes = requireContext().contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return@launch
            showPreview(bytes)
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentCaptureBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.btnSlotA.setOnClickListener { selectSlot("A") }
        binding.btnSlotB.setOnClickListener { selectSlot("B") }
        binding.btnTake.setOnClickListener { takePhoto() }
        binding.btnImport.setOnClickListener { pickerLauncher.launch(arrayOf("image/*")) }
        binding.btnRetake.setOnClickListener { clearPending() }
        binding.btnAccept.setOnClickListener { acceptPending() }
        ensureCameraPermission()
    }

    private fun selectSlot(slot: String) {
        activeSlot = slot
        binding.btnSlotA.setBackgroundColor(ContextCompat.getColor(requireContext(), if (slot == "A") R.color.fp_primary else android.R.color.transparent))
        // keep simple visual via stroke styles already in layout
    }

    private fun ensureCameraPermission() {
        when {
            ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED -> startCamera()
            else -> permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    private fun startCamera() {
        viewLifecycleOwner.lifecycleScope.launch {
            val result = appContainer().captureProvider.bindPreview(
                requireContext(),
                viewLifecycleOwner,
                binding.previewView.surfaceProvider
            )
            when (result) {
                is EngineResult.Ok -> {
                    imageCapture = result.value
                    binding.previewView.visibility = View.VISIBLE
                    binding.imgPreview.visibility = View.GONE
                }
                is EngineResult.Err -> binding.txtCaptureStatus.setText(R.string.capture_permission_denied)
            }
        }
    }

    private fun takePhoto() {
        val capture = imageCapture ?: return
        val temp = File(requireContext().cacheDir, "temp_capture_${activeSlot}.jpg")
        viewLifecycleOwner.lifecycleScope.launch {
            when (val result = appContainer().captureProvider.takePicture(capture, temp)) {
                is EngineResult.Ok -> {
                    pendingTemp = result.value
                    showPreview(result.value.readBytes())
                }
                is EngineResult.Err -> Toast.makeText(requireContext(), R.string.error_generic, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun showPreview(bytes: ByteArray) {
        pendingBytes = bytes
        val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        binding.imgPreview.setImageBitmap(bmp)
        binding.imgPreview.visibility = View.VISIBLE
        binding.previewView.visibility = View.GONE
        binding.txtCaptureStatus.setText(R.string.capture_status_ready)
        viewLifecycleOwner.lifecycleScope.launch {
            when (val q = appContainer().qualityEvaluator.evaluate(bytes)) {
                is EngineResult.Ok -> {
                    binding.txtQuality.text = when (q.value.state) {
                        QualityState.LOW -> getString(R.string.quality_low) + ": " + q.value.reasons.joinToString()
                        QualityState.ACCEPTABLE -> getString(R.string.quality_acceptable)
                        QualityState.UNKNOWN -> getString(R.string.quality_unknown)
                    }
                }
                is EngineResult.Err -> binding.txtQuality.setText(R.string.quality_unknown)
            }
        }
    }

    private fun clearPending() {
        pendingBytes = null
        pendingTemp?.delete()
        pendingTemp = null
        binding.imgPreview.setImageDrawable(null)
        binding.imgPreview.visibility = View.GONE
        binding.previewView.visibility = View.VISIBLE
        binding.txtCaptureStatus.setText(R.string.capture_temp_cleared)
        binding.txtQuality.setText(R.string.quality_unknown)
        ensureCameraPermission()
    }

    private fun acceptPending() {
        val bytes = pendingBytes ?: return
        viewLifecycleOwner.lifecycleScope.launch {
            val q = appContainer().qualityEvaluator.evaluate(bytes)
            val quality = (q as? EngineResult.Ok)?.value
            appContainer().sampleRepository.saveOriginal(
                bytes = bytes,
                fingerPosition = FingerPosition.UNKNOWN,
                subjectId = null,
                isSynthetic = false,
                qualityState = quality?.state ?: QualityState.UNKNOWN,
                qualityReasons = quality?.reasons ?: emptyList(),
                width = quality?.width ?: 0,
                height = quality?.height ?: 0
            )
            Toast.makeText(requireContext(), R.string.capture_saved, Toast.LENGTH_SHORT).show()
            clearPending()
        }
    }

    override fun onDestroyView() {
        // Discard unsaved temps
        if (pendingBytes != null) {
            pendingTemp?.delete()
            pendingBytes = null
        }
        appContainer().captureProvider.unbind()
        _binding = null
        super.onDestroyView()
    }
}
