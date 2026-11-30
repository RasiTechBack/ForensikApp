package id.rasi.forenprint.ui.report

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import id.rasi.forenprint.R
import id.rasi.forenprint.data.db.ReportEntity
import id.rasi.forenprint.data.model.EngineResult
import id.rasi.forenprint.databinding.FragmentReportsBinding
import id.rasi.forenprint.databinding.ItemReportBinding
import id.rasi.forenprint.util.appContainer
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ReportsFragment : Fragment() {
    private var _binding: FragmentReportsBinding? = null
    private val binding get() = _binding!!
    private val adapter = ReportAdapter { export(it) }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentReportsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.recyclerReports.layoutManager = LinearLayoutManager(requireContext())
        binding.recyclerReports.adapter = adapter
        binding.btnCreateReport.setOnClickListener { createReport() }
        viewLifecycleOwner.lifecycleScope.launch {
            appContainer().reportRepository.observeAll().collectLatest {
                adapter.submit(it)
                binding.txtEmpty.visibility = if (it.isEmpty()) View.VISIBLE else View.GONE
            }
        }
    }

    private fun createReport() {
        viewLifecycleOwner.lifecycleScope.launch {
            val sample = appContainer().sampleRepository.getAll().firstOrNull { !it.isSynthetic }
            if (sample == null) {
                Toast.makeText(requireContext(), R.string.report_need_sample, Toast.LENGTH_SHORT).show()
                return@launch
            }
            val report = appContainer().reportRepository.create(
                sampleId = sample.id,
                comparisonId = null,
                title = getString(R.string.report_title_local),
                fileRef = null
            )
            Toast.makeText(requireContext(), report.id, Toast.LENGTH_SHORT).show()
        }
    }

    private fun export(report: ReportEntity) {
        viewLifecycleOwner.lifecycleScope.launch {
            val sample = report.sampleId?.let { appContainer().sampleRepository.get(it) }
            val hashes = listOfNotNull(sample?.sha256Original)
            val images = if (sample != null) listOfNotNull(appContainer().sampleRepository.readOriginal(sample)) else emptyList()
            when (val result = appContainer().reportExporter.exportPdf(
                reportId = report.id,
                sampleIds = listOfNotNull(sample?.id),
                observations = "Pemeriksaan visual edukatif. Tidak ada keputusan identitas.",
                limitations = getString(R.string.report_limitations),
                hashes = hashes,
                includeImages = false,
                imageBytes = images,
                aiSummary = report.aiSummary
            )) {
                is EngineResult.Ok -> {
                    val share = Intent(Intent.ACTION_SEND).apply {
                        type = "application/pdf"
                        putExtra(Intent.EXTRA_STREAM, result.value)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    startActivity(Intent.createChooser(share, getString(R.string.report_export)))
                    Toast.makeText(requireContext(), R.string.report_exported, Toast.LENGTH_SHORT).show()
                }
                is EngineResult.Err -> Toast.makeText(requireContext(), R.string.error_generic, Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private class ReportAdapter(val onExport: (ReportEntity) -> Unit) : RecyclerView.Adapter<ReportAdapter.VH>() {
        private val items = mutableListOf<ReportEntity>()
        private val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
        fun submit(data: List<ReportEntity>) { items.clear(); items.addAll(data); notifyDataSetChanged() }
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val binding = ItemReportBinding.inflate(LayoutInflater.from(parent.context), parent, false)
            return VH(binding)
        }
        override fun getItemCount() = items.size
        override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(items[position])
        inner class VH(private val binding: ItemReportBinding) : RecyclerView.ViewHolder(binding.root) {
            fun bind(item: ReportEntity) {
                binding.txtReportId.text = item.id
                binding.txtReportMeta.text = "${item.title} · ${fmt.format(Date(item.createdAt))}"
                binding.btnExport.setOnClickListener { onExport(item) }
            }
        }
    }
}
