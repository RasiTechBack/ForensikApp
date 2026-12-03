package id.rasi.forenprint.ui.camera

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import id.rasi.forenprint.R
import id.rasi.forenprint.data.AnalyzeSession
import id.rasi.forenprint.data.model.EngineResult
import id.rasi.forenprint.data.model.FingerPosition
import id.rasi.forenprint.data.model.QualityState
import id.rasi.forenprint.databinding.FragmentCameraScanBinding
import id.rasi.forenprint.util.appContainer
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

class CameraScanFragment : Fragment() {
    private var _binding: FragmentCameraScanBinding? = null
    private val binding get() = _binding!!
    private var imageCapture: androidx.camera.core.ImageCapture? = null
    private var pendingBytes: ByteArray? = null
    private var refocusJob: Job? = null
    private var torchOn = false

    private val permissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startCamera() else binding.txtStatus.setText(R.string.capture_permission_denied)
    }

    private val pickerLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@registerForActivityResult
        viewLifecycleOwner.lifecycleScope.launch {
            val bytes = requireContext().contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return@launch
            showPreview(bytes)
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentCameraScanBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.btnGallery.setOnClickListener { pickerLauncher.launch(arrayOf("image/*")) }
        binding.btnShoot.setOnClickListener { takePhoto() }
        binding.btnAnalyze.setOnClickListener { analyze() }
        binding.btnTorch.setOnClickListener { toggleTorch() }
        ensureCameraPermission()
    }

    private fun ensureCameraPermission() {
        when {
            ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED -> startCamera()
            else -> permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun startCamera() {
        viewLifecycleOwner.lifecycleScope.launch {
            val captureProvider = appContainer().captureProvider
            when (
                val result = captureProvider.bindPreview(
                    requireContext(),
                    viewLifecycleOwner,
                    binding.previewView.surfaceProvider
                )
            ) {
                is EngineResult.Ok -> {
                    imageCapture = result.value
                    binding.previewView.visibility = View.VISIBLE
                    binding.imgPreview.visibility = View.GONE
                    // Macro / close-up AF + mild zoom for fingerprint distance
                    captureProvider.enableMacroCloseUp(binding.previewView.meteringPointFactory)
                    binding.txtStatus.setText(R.string.camera_macro_hint)
                    binding.previewView.setOnTouchListener { _, event ->
                        if (event.action == MotionEvent.ACTION_UP) {
                            val w = binding.previewView.width.coerceAtLeast(1)
                            val h = binding.previewView.height.coerceAtLeast(1)
                            val x = event.x / w
                            val y = event.y / h
                            captureProvider.focusAt(binding.previewView.meteringPointFactory, x, y)
                            binding.txtStatus.setText(R.string.camera_macro_focusing)
                            true
                        } else {
                            true
                        }
                    }
                    startPeriodicRefocus()
                }
                is EngineResult.Err -> binding.txtStatus.setText(R.string.capture_permission_denied)
            }
        }
    }

    private fun startPeriodicRefocus() {
        refocusJob?.cancel()
        refocusJob = viewLifecycleOwner.lifecycleScope.launch {
            val captureProvider = appContainer().captureProvider
            while (isActive) {
                delay(2500)
                if (binding.previewView.visibility == View.VISIBLE && pendingBytes == null) {
                    captureProvider.focusCenter(binding.previewView.meteringPointFactory)
                }
            }
        }
    }

    private fun toggleTorch() {
        torchOn = !torchOn
        val ok = appContainer().captureProvider.setTorch(torchOn)
        if (!ok) {
            torchOn = false
            Toast.makeText(requireContext(), R.string.camera_torch_unsupported, Toast.LENGTH_SHORT).show()
            return
        }
        binding.btnTorch.setText(if (torchOn) R.string.camera_torch_off else R.string.camera_torch_on)
        // Torch change can shift AF — refocus center for near finger.
        appContainer().captureProvider.focusCenter(binding.previewView.meteringPointFactory)
    }

    private fun takePhoto() {
        val capture = imageCapture ?: return
        val temp = File(requireContext().cacheDir, "scan_${System.currentTimeMillis()}.jpg")
        binding.txtStatus.setText(R.string.camera_macro_focusing)
        viewLifecycleOwner.lifecycleScope.launch {
            // One more center AF pass right before shutter
            appContainer().captureProvider.focusCenter(binding.previewView.meteringPointFactory)
            delay(350)
            when (val result = appContainer().captureProvider.takePicture(capture, temp)) {
                is EngineResult.Ok -> showPreview(result.value.readBytes())
                is EngineResult.Err -> Toast.makeText(requireContext(), R.string.error_generic, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun showPreview(bytes: ByteArray) {
        pendingBytes = bytes
        refocusJob?.cancel()
        runCatching { appContainer().captureProvider.setTorch(false) }
        torchOn = false
        binding.btnTorch.setText(R.string.camera_torch_on)
        binding.imgPreview.setImageBitmap(BitmapFactory.decodeByteArray(bytes, 0, bytes.size))
        binding.imgPreview.visibility = View.VISIBLE
        binding.previewView.visibility = View.GONE
        binding.txtStatus.setText(R.string.capture_status_ready)
        analyze()
    }

    private fun analyze() {
        val bytes = pendingBytes
        if (bytes == null) {
            Toast.makeText(requireContext(), R.string.camera_need_photo, Toast.LENGTH_SHORT).show()
            return
        }
        binding.progress.visibility = View.VISIBLE
        binding.btnAnalyze.isEnabled = false
        binding.txtStatus.setText(R.string.camera_analyzing)
        viewLifecycleOwner.lifecycleScope.launch {
            val c = appContainer()
            c.settingsRepository.setAiEnabled(true)
            val enhance = c.enhancementEngine.enhance(bytes)
            val bw = (enhance as? EngineResult.Ok)?.value?.bwPng
            val quality = when (val q = c.qualityEvaluator.evaluate(bytes)) {
                is EngineResult.Ok -> q.value
                else -> null
            }
            val ai = when (val r = c.openAiAnalyzeRepository.analyze(bytes, "image/jpeg", "id", true)) {
                is EngineResult.Ok -> r.value
                is EngineResult.Err -> null
            }
            if (ai == null) {
                binding.progress.visibility = View.GONE
                binding.btnAnalyze.isEnabled = true
                Toast.makeText(requireContext(), R.string.error_generic, Toast.LENGTH_SHORT).show()
                return@launch
            }
            val tags = (ai.featureTags + ai.matchHints).distinct()
            val match = c.sampleRepository.findLocalMatch(tags)
            AnalyzeSession.lastImageBytes = bytes
            AnalyzeSession.lastMime = "image/jpeg"
            AnalyzeSession.lastAnalyze = ai
            AnalyzeSession.lastMatch = match
            AnalyzeSession.lastBwPng = bw
            AnalyzeSession.lastSampleId = match?.sampleId

            val saved = c.sampleRepository.saveWithAi(
                bytes = bytes,
                fingerPosition = FingerPosition.UNKNOWN,
                qualityState = when (ai.quality) {
                    "good", "acceptable" -> QualityState.ACCEPTABLE
                    "low" -> QualityState.LOW
                    else -> quality?.state ?: QualityState.UNKNOWN
                },
                qualityReasons = quality?.reasons ?: emptyList(),
                width = quality?.width ?: 0,
                height = quality?.height ?: 0,
                aiSummary = ai.summary,
                featureTags = tags,
                vectorSvg = ai.vectorSvg,
                bwBytes = bw,
                personLabel = match?.personLabel,
                personNotes = match?.personNotes
            )
            AnalyzeSession.lastSampleId = saved.id

            binding.progress.visibility = View.GONE
            binding.btnAnalyze.isEnabled = true
            findNavController().navigate(R.id.resultFragment)
        }
    }

    override fun onDestroyView() {
        refocusJob?.cancel()
        appContainer().captureProvider.unbind()
        super.onDestroyView()
        _binding = null
    }
}
