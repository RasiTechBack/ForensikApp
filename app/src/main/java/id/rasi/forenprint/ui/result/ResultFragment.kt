package id.rasi.forenprint.ui.result

import android.graphics.BitmapFactory
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.webkit.WebSettings
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import id.rasi.forenprint.R
import id.rasi.forenprint.data.AnalyzeSession
import id.rasi.forenprint.databinding.FragmentResultBinding
import id.rasi.forenprint.util.appContainer
import kotlinx.coroutines.launch

class ResultFragment : Fragment() {
    private var _binding: FragmentResultBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentResultBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.btnSave.setOnClickListener { savePerson() }
        render()
    }

    override fun onResume() {
        super.onResume()
        render()
    }

    private fun render() {
        val ai = AnalyzeSession.lastAnalyze
        if (ai == null) {
            binding.txtEmpty.visibility = View.VISIBLE
            binding.panelContent.visibility = View.GONE
            return
        }
        binding.txtEmpty.visibility = View.GONE
        binding.panelContent.visibility = View.VISIBLE

        val match = AnalyzeSession.lastMatch
        if (match != null && !match.personLabel.isNullOrBlank()) {
            binding.txtMatchBanner.text = getString(R.string.result_match_found) +
                " · ${match.personLabel} (${(match.score * 100).toInt()}%)"
            binding.edtLabel.setText(match.personLabel)
            binding.edtNotes.setText(match.personNotes.orEmpty())
        } else {
            binding.txtMatchBanner.text = getString(R.string.result_no_match)
        }

        AnalyzeSession.lastBwPng?.let { bw ->
            binding.imgBw.setImageBitmap(BitmapFactory.decodeByteArray(bw, 0, bw.size))
        }

        val svg = ai.vectorSvg
        if (!svg.isNullOrBlank()) {
            binding.webVector.visibility = View.VISIBLE
            binding.webVector.settings.javaScriptEnabled = false
            binding.webVector.settings.cacheMode = WebSettings.LOAD_NO_CACHE
            val html = "<html><body style='margin:0;background:#fff'>$svg</body></html>"
            binding.webVector.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
        } else {
            binding.webVector.visibility = View.GONE
        }

        binding.txtSummary.text = ai.summary
        val details = buildString {
            appendLine("Quality: ${ai.quality}")
            appendLine("Ridge: ${ai.ridgeClarity}")
            if (ai.observations.isNotEmpty()) {
                appendLine()
                appendLine("Observasi:")
                ai.observations.forEach { appendLine("• $it") }
            }
            if (ai.suggestions.isNotEmpty()) {
                appendLine()
                appendLine("Saran:")
                ai.suggestions.forEach { appendLine("• $it") }
            }
            if (ai.limitations.isNotEmpty()) {
                appendLine()
                appendLine("Batasan:")
                ai.limitations.forEach { appendLine("• $it") }
            }
            if (ai.fromLocalFallback) appendLine("\n(Fallback lokal — proxy AI tidak merespons)")
        }
        binding.txtDetails.text = details

        binding.txtPoints.text = if (ai.minutiaeHints.isEmpty()) {
            "—"
        } else {
            ai.minutiaeHints.joinToString("\n") {
                "• ${it.type} @(${"%.2f".format(it.xNorm)}, ${"%.2f".format(it.yNorm)}) — ${it.note}"
            }
        }
    }

    private fun savePerson() {
        val sampleId = AnalyzeSession.lastSampleId
        if (sampleId == null) {
            Toast.makeText(requireContext(), R.string.result_no_data, Toast.LENGTH_SHORT).show()
            return
        }
        val label = binding.edtLabel.text?.toString()?.trim().orEmpty()
        val notes = binding.edtNotes.text?.toString()?.trim().orEmpty()
        viewLifecycleOwner.lifecycleScope.launch {
            appContainer().sampleRepository.updatePerson(
                sampleId,
                label.ifBlank { null },
                notes.ifBlank { null }
            )
            Toast.makeText(requireContext(), R.string.result_save, Toast.LENGTH_SHORT).show()
            AnalyzeSession.lastMatch = AnalyzeSession.lastMatch?.copy(
                personLabel = label.ifBlank { null },
                personNotes = notes.ifBlank { null }
            )
            render()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
