package id.rasi.forenprint.ui.inspect

import android.graphics.BitmapFactory
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import id.rasi.forenprint.R
import id.rasi.forenprint.data.model.EngineResult
import id.rasi.forenprint.data.model.QualityState
import id.rasi.forenprint.databinding.FragmentInspectBinding
import id.rasi.forenprint.util.appContainer
import kotlinx.coroutines.launch

class InspectFragment : Fragment() {
    private var _binding: FragmentInspectBinding? = null
    private val binding get() = _binding!!
    private var original: ByteArray? = null
    private var clean: ByteArray? = null
    private var bw: ByteArray? = null
    private var sampleId: String? = null
    private var metaText: String = ""
    private var selectedTab = 0

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentInspectBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        // Keep hidden TabLayout in sync for compatibility.
        listOf(
            R.string.inspect_tab_original,
            R.string.inspect_tab_clean,
            R.string.inspect_tab_bw,
            R.string.inspect_tab_detail
        ).forEach { binding.tabModes.addTab(binding.tabModes.newTab().setText(it)) }

        binding.btnTabOriginal.setOnClickListener { selectTab(0) }
        binding.btnTabClean.setOnClickListener { selectTab(1) }
        binding.btnTabBw.setOnClickListener { selectTab(2) }
        binding.btnTabDetail.setOnClickListener { selectTab(3) }
        binding.btnProcess.setOnClickListener { process() }
        binding.btnResetView.setOnClickListener { selectTab(0) }
        loadSample(arguments?.getString("sampleId"))
    }

    private fun selectTab(index: Int) {
        selectedTab = index
        styleTab(binding.btnTabOriginal, index == 0)
        styleTab(binding.btnTabClean, index == 1)
        styleTab(binding.btnTabBw, index == 2)
        styleTab(binding.btnTabDetail, index == 3)
        binding.tabModes.getTabAt(index)?.select()
        showTab(index)
    }

    private fun styleTab(button: MaterialButton, selected: Boolean) {
        if (selected) {
            button.setBackgroundColor(ContextCompat.getColor(requireContext(), R.color.fp_primary))
            button.setTextColor(ContextCompat.getColor(requireContext(), R.color.fp_on_primary))
            button.strokeWidth = 0
        } else {
            button.setBackgroundColor(ContextCompat.getColor(requireContext(), R.color.fp_surface))
            button.setTextColor(ContextCompat.getColor(requireContext(), R.color.fp_primary))
            button.strokeWidth = 1
            button.strokeColor = ContextCompat.getColorStateList(requireContext(), R.color.fp_border)
        }
    }

    private fun loadSample(preferredId: String?) {
        viewLifecycleOwner.lifecycleScope.launch {
            val all = appContainer().sampleRepository.getAll().filter { !it.isSynthetic }
            val sample = preferredId?.let { id -> all.firstOrNull { it.id == id } } ?: all.firstOrNull()
            if (sample == null) {
                binding.txtMeta.setText(R.string.inspect_no_sample)
                binding.txtMetaQuality.setText(R.string.quality_unknown)
                binding.txtMetaEngine.text = "—"
                binding.txtMetaStatus.setText(R.string.inspect_status_pending)
                return@launch
            }
            sampleId = sample.id
            original = appContainer().sampleRepository.readOriginal(sample)
            clean = appContainer().sampleRepository.readProcessed(sample)
            bw = appContainer().sampleRepository.readBw(sample)
            metaText = "ID=${sample.id} hash=${sample.sha256Original.take(16)}… ${sample.width}x${sample.height} quality=${sample.qualityState} scale=${sample.scaleState} engine=${sample.engineVersion ?: "-"}"
            binding.txtMeta.text = metaText
            binding.txtMetaEngine.text = sample.engineVersion ?: "—"
            binding.txtMetaQuality.text = when (sample.qualityState) {
                QualityState.LOW -> getString(R.string.quality_low)
                QualityState.ACCEPTABLE -> getString(R.string.quality_acceptable)
                QualityState.UNKNOWN -> getString(R.string.quality_unknown)
            }
            val processed = sample.processedRef != null
            binding.txtMetaStatus.setText(if (processed) R.string.inspect_status_ready else R.string.inspect_status_pending)
            selectTab(0)
        }
    }

    private fun process() {
        val bytes = original ?: return
        val id = sampleId ?: return
        viewLifecycleOwner.lifecycleScope.launch {
            when (val result = appContainer().enhancementEngine.enhance(bytes)) {
                is EngineResult.Ok -> {
                    val beforeHash = appContainer().secureFileStore.sha256(bytes)
                    clean = result.value.cleanPng
                    bw = result.value.bwPng
                    appContainer().sampleRepository.attachProcessed(id, result.value.cleanPng, result.value.bwPng, result.value.engineVersion)
                    val after = appContainer().sampleRepository.get(id)
                    val afterOriginal = after?.let { appContainer().sampleRepository.readOriginal(it) }
                    val afterHash = afterOriginal?.let { appContainer().secureFileStore.sha256(it) }
                    metaText += " | processed=${result.value.engineVersion} hashStable=${beforeHash == afterHash}"
                    binding.txtMeta.text = metaText
                    binding.txtMetaEngine.text = result.value.engineVersion
                    binding.txtMetaStatus.setText(R.string.inspect_status_ready)
                    selectTab(1)
                }
                is EngineResult.Err -> Toast.makeText(requireContext(), R.string.error_process, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun showTab(index: Int) {
        val bytes = when (index) {
            0 -> original
            1 -> clean ?: original
            2 -> bw ?: original
            else -> bw ?: clean ?: original
        }
        if (bytes == null) {
            binding.txtMeta.setText(R.string.inspect_no_sample)
            return
        }
        binding.imgInspect.setImageBitmap(BitmapFactory.decodeByteArray(bytes, 0, bytes.size))
        if (index == 3) {
            binding.txtMeta.text = metaText + "\n" + getString(R.string.inspect_detail_unvalidated)
        } else {
            binding.txtMeta.text = metaText
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
