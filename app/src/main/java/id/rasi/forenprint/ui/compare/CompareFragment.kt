package id.rasi.forenprint.ui.compare

import android.graphics.BitmapFactory
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import id.rasi.forenprint.R
import id.rasi.forenprint.data.db.SampleEntity
import id.rasi.forenprint.data.model.ComparisonState
import id.rasi.forenprint.data.model.EngineResult
import id.rasi.forenprint.databinding.FragmentCompareBinding
import id.rasi.forenprint.util.appContainer
import kotlinx.coroutines.launch

class CompareFragment : Fragment() {
    private var _binding: FragmentCompareBinding? = null
    private val binding get() = _binding!!
    private var sampleA: SampleEntity? = null
    private var sampleB: SampleEntity? = null

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentCompareBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.btnPickA.setOnClickListener { pick(true) }
        binding.btnPickB.setOnClickListener { pick(false) }
        binding.btnRunCompare.setOnClickListener { runCompare() }
        binding.btnOverlay.setOnClickListener {
            Toast.makeText(requireContext(), R.string.compare_visual_only, Toast.LENGTH_SHORT).show()
        }
        binding.btnMakeReport.setOnClickListener {
            findNavController().navigate(R.id.reportsFragment)
        }
        binding.txtRowConclusion.setText(R.string.compare_inconclusive_label)
        binding.txtStatusBanner.setText(R.string.compare_status_review)
    }

    private fun pick(isA: Boolean) {
        viewLifecycleOwner.lifecycleScope.launch {
            val samples = appContainer().sampleRepository.getAll()
            if (samples.isEmpty()) {
                Toast.makeText(requireContext(), R.string.compare_empty, Toast.LENGTH_SHORT).show()
                return@launch
            }
            val labels = samples.map { "${it.id} (${it.fingerPosition})" }.toTypedArray()
            AlertDialog.Builder(requireContext())
                .setTitle(if (isA) R.string.compare_pick_a else R.string.compare_pick_b)
                .setItems(labels) { _, which -> applyPick(isA, samples[which]) }
                .show()
        }
    }

    private fun applyPick(isA: Boolean, sample: SampleEntity) {
        viewLifecycleOwner.lifecycleScope.launch {
            val bytes = appContainer().sampleRepository.readOriginal(sample) ?: return@launch
            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            if (isA) {
                sampleA = sample
                binding.imgA.setImageBitmap(bmp)
                binding.btnPickA.text = sample.id
            } else {
                sampleB = sample
                binding.imgB.setImageBitmap(bmp)
                binding.btnPickB.text = sample.id
            }
            val demo = (sampleA?.isSynthetic == true) || (sampleB?.isSynthetic == true)
            binding.txtDemoBadge.visibility = if (demo) View.VISIBLE else View.GONE
            updateScaleRow()
        }
    }

    private fun updateScaleRow() {
        val a = sampleA
        val b = sampleB
        if (a == null || b == null) {
            binding.txtRowScale.setText(R.string.compare_scale_unverified)
            return
        }
        val calibrated = a.scaleState.name == "CALIBRATED" && b.scaleState.name == "CALIBRATED"
        binding.txtRowScale.text = if (calibrated) "CALIBRATED" else getString(R.string.compare_scale_unverified)
    }

    private fun runCompare() {
        val a = sampleA
        val b = sampleB
        if (a == null || b == null) {
            binding.txtCompareResult.setText(R.string.compare_empty)
            return
        }
        viewLifecycleOwner.lifecycleScope.launch {
            val bytesA = appContainer().sampleRepository.readOriginal(a) ?: return@launch
            val bytesB = appContainer().sampleRepository.readOriginal(b) ?: return@launch
            val isDemo = a.isSynthetic || b.isSynthetic
            val scaleVerified = a.scaleState.name == "CALIBRATED" && b.scaleState.name == "CALIBRATED"
            when (val result = appContainer().comparisonEngine.compare(bytesA, bytesB, scaleVerified, isDemo)) {
                is EngineResult.Ok -> {
                    // Never claim identity match — keep visual / INCONCLUSIVE.
                    val state = result.value.state
                    val label = when (state) {
                        ComparisonState.VISUAL_ONLY -> "VISUAL_ONLY"
                        ComparisonState.INCONCLUSIVE,
                        ComparisonState.EXPERIMENTAL_SCORE -> getString(R.string.compare_inconclusive_label)
                    }
                    binding.txtRowConclusion.text = if (state == ComparisonState.VISUAL_ONLY && scaleVerified) {
                        "VISUAL_ONLY"
                    } else {
                        getString(R.string.compare_inconclusive_label)
                    }
                    binding.txtStatusBanner.setText(R.string.compare_status_review)
                    binding.txtCompareResult.text = "$label: ${result.value.notes}"
                    if (state != ComparisonState.VISUAL_ONLY || !scaleVerified) {
                        binding.txtCompareResult.append("\n" + getString(R.string.compare_inconclusive))
                    }
                    if (isDemo) {
                        binding.txtCompareResult.append("\n" + getString(R.string.compare_demo_badge))
                    }
                    appContainer().comparisonRepository.save(
                        sampleAId = a.id,
                        sampleBId = b.id,
                        state = if (state == ComparisonState.EXPERIMENTAL_SCORE && !scaleVerified) {
                            ComparisonState.INCONCLUSIVE
                        } else {
                            state
                        },
                        notes = binding.edtNotes.text?.toString(),
                        engineVersion = result.value.engineVersion,
                        isDemo = isDemo,
                        encryptNotes = { appContainer().secureFileStore.encryptField(it) }
                    )
                }
                is EngineResult.Err -> Toast.makeText(requireContext(), R.string.error_generic, Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
