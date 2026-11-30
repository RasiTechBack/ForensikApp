package id.rasi.forenprint.ui.history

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
import id.rasi.forenprint.data.db.SampleEntity
import id.rasi.forenprint.data.model.EngineResult
import id.rasi.forenprint.data.repo.OpenAiAnalyzeRepository
import id.rasi.forenprint.databinding.FragmentHistoryBinding
import id.rasi.forenprint.databinding.ItemHistoryBinding
import id.rasi.forenprint.util.appContainer
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class HistoryFragment : Fragment() {
    private var _binding: FragmentHistoryBinding? = null
    private val binding get() = _binding!!
    private val selectedIds: LinkedHashSet<String> = linkedSetOf()
    private lateinit var adapter: HistoryAdapter

    private fun toggleCompare(sample: SampleEntity) {
        if (selectedIds.contains(sample.id)) {
            selectedIds.remove(sample.id)
        } else {
            if (selectedIds.size >= 5) {
                Toast.makeText(requireContext(), R.string.history_compare_full, Toast.LENGTH_SHORT).show()
                return
            }
            selectedIds.add(sample.id)
        }
        refreshCompareBar()
        adapter.notifyDataSetChanged()
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentHistoryBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        adapter = HistoryAdapter(
            onAdd = { sample -> toggleCompare(sample) },
            isSelected = { id -> selectedIds.contains(id) }
        )
        binding.recyclerHistory.layoutManager = LinearLayoutManager(requireContext())
        binding.recyclerHistory.adapter = adapter
        binding.btnRunCompare.setOnClickListener { runCompare() }
        viewLifecycleOwner.lifecycleScope.launch {
            appContainer().archiveRepository.observeSamples().collectLatest { list ->
                val items = list.filter { !it.isSynthetic }
                adapter.submit(items)
                binding.txtEmpty.visibility = if (items.isEmpty()) View.VISIBLE else View.GONE
            }
        }
        refreshCompareBar()
    }

    private fun refreshCompareBar() {
        binding.txtCompareBar.text = getString(R.string.history_compare) + " · ${selectedIds.size}/5"
    }

    private fun runCompare() {
        if (selectedIds.size < 2) {
            Toast.makeText(requireContext(), R.string.history_compare, Toast.LENGTH_SHORT).show()
            return
        }
        viewLifecycleOwner.lifecycleScope.launch {
            binding.txtCompareResult.text = getString(R.string.camera_analyzing)
            val c = appContainer()
            val items = mutableListOf<OpenAiAnalyzeRepository.CompareItem>()
            for (id in selectedIds) {
                val sample = c.sampleRepository.get(id) ?: continue
                val bytes = c.sampleRepository.readOriginal(sample)
                items += OpenAiAnalyzeRepository.CompareItem(
                    id = sample.id,
                    featureTags = sample.featureTags?.split(',')?.filter { it.isNotBlank() },
                    summary = sample.aiSummary,
                    imageBytes = bytes,
                    mimeType = "image/jpeg"
                )
            }
            when (val result = c.openAiAnalyzeRepository.compareAi(items, "id")) {
                is EngineResult.Ok -> {
                    binding.txtCompareResult.text = buildString {
                        appendLine(result.value.conclusion)
                        appendLine(result.value.summary)
                        result.value.pairs.forEach { appendLine("• $it") }
                        result.value.limitations.forEach { appendLine("! $it") }
                    }
                }
                is EngineResult.Err -> {
                    binding.txtCompareResult.text = result.error.message
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private class HistoryAdapter(
        private val onAdd: (SampleEntity) -> Unit,
        private val isSelected: (String) -> Boolean
    ) : RecyclerView.Adapter<HistoryAdapter.VH>() {
        private val items = mutableListOf<SampleEntity>()
        private val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
        fun submit(data: List<SampleEntity>) {
            items.clear(); items.addAll(data); notifyDataSetChanged()
        }
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val binding = ItemHistoryBinding.inflate(LayoutInflater.from(parent.context), parent, false)
            return VH(binding)
        }
        override fun getItemCount() = items.size
        override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(items[position])
        inner class VH(private val binding: ItemHistoryBinding) : RecyclerView.ViewHolder(binding.root) {
            fun bind(item: SampleEntity) {
                val label = item.personLabel?.takeIf { it.isNotBlank() } ?: item.id
                binding.txtId.text = label
                binding.txtMeta.text = "${item.id} · ${fmt.format(Date(item.capturedAt))} · ${item.width}x${item.height}"
                binding.btnAddCompare.text = if (isSelected(item.id)) "✓ Compare" else binding.root.context.getString(R.string.history_add_compare)
                binding.btnAddCompare.setOnClickListener { onAdd(item) }
            }
        }
    }
}
