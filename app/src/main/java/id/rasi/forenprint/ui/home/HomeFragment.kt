package id.rasi.forenprint.ui.home

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import id.rasi.forenprint.R
import id.rasi.forenprint.data.DemoSeeder
import id.rasi.forenprint.databinding.FragmentHomeBinding
import id.rasi.forenprint.util.appContainer
import kotlinx.coroutines.launch

class HomeFragment : Fragment() {
    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.btnCapture.setOnClickListener { findNavController().navigate(R.id.captureFragment) }
        binding.btnRegister.setOnClickListener { findNavController().navigate(R.id.registerFragment) }
        binding.btnCompare.setOnClickListener { findNavController().navigate(R.id.compareFragment) }
        binding.btnArchive.setOnClickListener { findNavController().navigate(R.id.archiveFragment) }
        binding.btnReports.setOnClickListener { findNavController().navigate(R.id.reportsFragment) }
        binding.btnAi.setOnClickListener { findNavController().navigate(R.id.aiAssistantFragment) }
        refresh()
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() {
        val c = appContainer()
        viewLifecycleOwner.lifecycleScope.launch {
            runCatching { DemoSeeder.ensureSyntheticSamples(c, requireContext()) }
            val summary = c.sampleRepository.homeSummary(c.comparisonRepository.count(), c.reportRepository.count())
            // Bind real Room counts only — never hardcode mockup stats.
            binding.txtSummarySamples.text = summary.samples.toString()
            binding.txtSummaryInspections.text = summary.inspections.toString()
            binding.txtSummaryReports.text = summary.reports.toString()
            binding.txtSummaryComparisons.text = getString(R.string.home_summary_comparisons, summary.comparisons)
            binding.txtEmptyHint.visibility = if (summary.samples == 0) View.VISIBLE else View.GONE
            // Hide proportion/percentage stats until real data exists (no fake %).
            binding.txtStatsHint.visibility = if (summary.samples == 0) View.VISIBLE else View.GONE
            binding.txtStatusAi.setText(
                if (c.settingsRepository.isAiEnabled()) R.string.home_status_ai_on else R.string.home_status_ai_off
            )
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
