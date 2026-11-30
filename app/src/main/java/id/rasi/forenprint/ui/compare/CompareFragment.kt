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
        // Overlay simulation removed — educational visual side-by-side only.
        binding.btnOverlay.visibility = View.GONE
        binding.btnMakeReport.setOnClickListener {
            findNavController().navigate(R.id.reportsFragment)
        }
        binding.txtDemoBadge.visibility = View.GONE
        binding.txtRowConclusion.setText(R.string.compare_inconclusive_label)
        binding.txtStatusBanner.setText(R.string.compare_status_review)
        binding.txtRowScale.setText(R.string.compare_scale_unverified)
    }

    private fun pick(isA: Boolean) {
        viewLifecycleOwner.lifecycleScope.launch {
            val samples = appContainer().sampleRepository.getAll().filter { !it.isSynthetic }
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
            binding.txtDemoBadge.visibility = View.GONE
            updateScaleRow()
        }
    }

    private fun updateScaleRow() {
        binding.txtRowScale.setText(R.string.compare_scale_unverified)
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
            when (val result = appContainer().comparisonEngine.compare(bytesA, bytesB, scaleVerified = false, isDemo = false)) {
                is EngineResult.Ok -> {
                    binding.txtRowConclusion.setText(R.string.compare_inconclusive_label)
                    binding.txtStatusBanner.setText(R.string.compare_status_review)
                    binding.txtCompareResult.text = getString(R.string.compare_edu_result, result.value.notes)
                    appContainer().comparisonRepository.save(
                        sampleAId = a.id,
                        sampleBId = b.id,
                        state = ComparisonState.INCONCLUSIVE,
                        notes = binding.edtNotes.text?.toString(),
                        engineVersion = result.value.engineVersion,
                        isDemo = false,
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
