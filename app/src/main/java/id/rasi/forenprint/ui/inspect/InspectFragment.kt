package id.rasi.forenprint.ui.inspect

import android.graphics.BitmapFactory
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import id.rasi.forenprint.R
import id.rasi.forenprint.data.model.EngineResult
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

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentInspectBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val tabs = listOf(
            R.string.inspect_tab_original,
            R.string.inspect_tab_clean,
            R.string.inspect_tab_bw,
            R.string.inspect_tab_detail
        )
        tabs.forEach { binding.tabModes.addTab(binding.tabModes.newTab().setText(it)) }
        binding.tabModes.addOnTabSelectedListener(object : com.google.android.material.tabs.TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: com.google.android.material.tabs.TabLayout.Tab?) = showTab(tab?.position ?: 0)
            override fun onTabUnselected(tab: com.google.android.material.tabs.TabLayout.Tab?) {}
            override fun onTabReselected(tab: com.google.android.material.tabs.TabLayout.Tab?) {}
        })
        binding.btnProcess.setOnClickListener { process() }
        binding.btnResetView.setOnClickListener { showTab(0) }
        loadLatest()
    }

    private fun loadLatest() {
        viewLifecycleOwner.lifecycleScope.launch {
            val sample = appContainer().sampleRepository.getAll().firstOrNull()
            if (sample == null) {
                binding.txtMeta.setText(R.string.inspect_no_sample)
                return@launch
            }
            sampleId = sample.id
            original = appContainer().sampleRepository.readOriginal(sample)
            clean = appContainer().sampleRepository.readProcessed(sample)
            bw = appContainer().sampleRepository.readBw(sample)
            metaText = "ID=${sample.id} hash=${sample.sha256Original.take(16)}… ${sample.width}x${sample.height} quality=${sample.qualityState} scale=${sample.scaleState} engine=${sample.engineVersion ?: "-"}"
            if (sample.isSynthetic) metaText += " | DEMO"
            binding.txtMeta.text = metaText
            showTab(0)
        }
    }

    private fun process() {
        val bytes = original ?: return
        val id = sampleId ?: return
        viewLifecycleOwner.lifecycleScope.launch {
            when (val result = appContainer().enhancementEngine.enhance(bytes)) {
                is EngineResult.Ok -> {
                    // Verify original hash unchanged conceptually — we never overwrite original bytes
                    val beforeHash = appContainer().secureFileStore.sha256(bytes)
                    clean = result.value.cleanPng
                    bw = result.value.bwPng
                    appContainer().sampleRepository.attachProcessed(id, result.value.cleanPng, result.value.bwPng, result.value.engineVersion)
                    val after = appContainer().sampleRepository.get(id)
                    val afterOriginal = after?.let { appContainer().sampleRepository.readOriginal(it) }
                    val afterHash = afterOriginal?.let { appContainer().secureFileStore.sha256(it) }
                    metaText += " | processed=${result.value.engineVersion} hashStable=${beforeHash == afterHash}"
                    binding.txtMeta.text = metaText
                    binding.tabModes.getTabAt(1)?.select()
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
