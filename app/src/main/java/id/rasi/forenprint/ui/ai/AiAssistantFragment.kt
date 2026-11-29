package id.rasi.forenprint.ui.ai

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import id.rasi.forenprint.R
import id.rasi.forenprint.data.model.AiTask
import id.rasi.forenprint.data.model.EngineResult
import id.rasi.forenprint.databinding.FragmentAiBinding
import id.rasi.forenprint.util.appContainer
import kotlinx.coroutines.launch

class AiAssistantFragment : Fragment() {
    private var _binding: FragmentAiBinding? = null
    private val binding get() = _binding!!
    private val tasks = AiTask.entries
    private var lastOutput: String = ""

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentAiBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val labels = listOf(
            getString(R.string.ai_task_summary),
            getString(R.string.ai_task_quality),
            getString(R.string.ai_task_explain),
            getString(R.string.ai_task_draft),
            getString(R.string.ai_task_limits)
        )
        binding.spinnerTask.adapter = ArrayAdapter(requireContext(), android.R.layout.simple_spinner_dropdown_item, labels)
        binding.txtFactsPreview.text = factsPreview()
        binding.txtAiStatus.setText(
            if (appContainer().settingsRepository.isAiEnabled()) R.string.home_status_ai_on else R.string.ai_off
        )
        binding.btnSendAi.setOnClickListener { runAi(forceLocal = false) }
        binding.btnLocalFallback.setOnClickListener { runAi(forceLocal = true) }
        binding.btnDeleteSummary.setOnClickListener {
            lastOutput = ""
            binding.txtAiOutput.text = ""
        }
    }

    private fun factsPreview(): String = """
        blurStatus=unknown
        lightingCategory=unknown
        widthPx=0
        heightPx=0
        processingMethod=bitmap-opencv-compatible
        inspectionStatus=visual_only
        limitationsPreset=edu_prototype
    """.trimIndent()

    private fun runAi(forceLocal: Boolean) {
        if (!binding.chkAiConsent.isChecked) {
            Toast.makeText(requireContext(), R.string.register_consent_required, Toast.LENGTH_SHORT).show()
            return
        }
        val task = tasks[binding.spinnerTask.selectedItemPosition]
        val facts = mapOf(
            "blurStatus" to "unknown",
            "lightingCategory" to "unknown",
            "widthPx" to 0,
            "heightPx" to 0,
            "processingMethod" to "bitmap-opencv-compatible",
            "inspectionStatus" to "visual_only",
            "limitationsPreset" to "edu_prototype"
        )
        viewLifecycleOwner.lifecycleScope.launch {
            val settings = appContainer().settingsRepository
            val wasEnabled = settings.isAiEnabled()
            if (forceLocal) settings.setAiEnabled(false)
            try {
                when (val result = appContainer().aiSummaryRepository.summarize(task, "id", facts)) {
                    is EngineResult.Ok -> {
                        lastOutput = buildString {
                            appendLine(result.value.summary)
                            appendLine()
                            appendLine("Observasi: " + result.value.observations.joinToString())
                            appendLine("Batasan: " + result.value.limitations.joinToString())
                            appendLine("Saran: " + result.value.suggestions.joinToString())
                            if (result.value.fromLocalFallback) appendLine("(template lokal)")
                        }
                        binding.txtAiOutput.text = lastOutput
                    }
                    is EngineResult.Err -> {
                        Toast.makeText(requireContext(), R.string.ai_error_friendly, Toast.LENGTH_SHORT).show()
                    }
                }
            } finally {
                if (forceLocal) settings.setAiEnabled(wasEnabled)
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
