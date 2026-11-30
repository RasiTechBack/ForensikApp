package id.rasi.forenprint.ui.home

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import id.rasi.forenprint.R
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
        // Simplified destinations: Home / Camera / Result / History / Database
        binding.btnCapture.setOnClickListener { findNavController().navigate(R.id.cameraFragment) }
        binding.btnRegister.setOnClickListener { findNavController().navigate(R.id.resultFragment) }
        binding.btnCompare.setOnClickListener { findNavController().navigate(R.id.historyFragment) }
        binding.btnArchive.setOnClickListener { findNavController().navigate(R.id.databaseFragment) }
        binding.btnReports.setOnClickListener { findNavController().navigate(R.id.resultFragment) }
        binding.btnAi.setOnClickListener { findNavController().navigate(R.id.databaseFragment) }
        binding.btnHomeMenu.visibility = View.GONE
        binding.txtEduBanner.setText(R.string.home_online_banner)
        refresh()
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() {
        val c = appContainer()
        c.settingsRepository.setAiEnabled(true)
        viewLifecycleOwner.lifecycleScope.launch {
            runCatching { c.sampleRepository.purgeSyntheticSamples() }
            val summary = c.sampleRepository.homeSummary(c.comparisonRepository.count(), c.reportRepository.count())
            binding.txtSummarySamples.text = summary.samples.toString()
            binding.txtSummaryInspections.text = summary.inspections.toString()
            binding.txtSummaryReports.text = summary.reports.toString()
            binding.txtSummaryComparisons.text = getString(R.string.home_summary_comparisons, summary.comparisons)
            binding.txtEmptyHint.visibility = if (summary.samples == 0) View.VISIBLE else View.GONE
            binding.txtStatsHint.visibility = View.GONE
            binding.txtStatusAi.setText(R.string.home_status_ai_on)
            binding.txtAiCardStatus.setText(R.string.home_status_ai_on)
            binding.txtStatusLocal.setText(R.string.home_online_banner)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
