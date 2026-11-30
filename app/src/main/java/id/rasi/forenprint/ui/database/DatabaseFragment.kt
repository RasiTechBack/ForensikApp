package id.rasi.forenprint.ui.database

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import id.rasi.forenprint.data.db.SampleEntity
import id.rasi.forenprint.databinding.FragmentDatabaseBinding
import id.rasi.forenprint.databinding.ItemHistoryBinding
import id.rasi.forenprint.util.appContainer
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class DatabaseFragment : Fragment() {
    private var _binding: FragmentDatabaseBinding? = null
    private val binding get() = _binding!!
    private val adapter = DbAdapter()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentDatabaseBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.recyclerDb.layoutManager = LinearLayoutManager(requireContext())
        binding.recyclerDb.adapter = adapter
        viewLifecycleOwner.lifecycleScope.launch {
            appContainer().archiveRepository.observeSamples().collectLatest { list ->
                val people = list.filter { !it.isSynthetic && (!it.personLabel.isNullOrBlank() || !it.aiSummary.isNullOrBlank()) }
                adapter.submit(people)
                binding.txtEmpty.visibility = if (people.isEmpty()) View.VISIBLE else View.GONE
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private class DbAdapter : RecyclerView.Adapter<DbAdapter.VH>() {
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
        class VH(private val binding: ItemHistoryBinding) : RecyclerView.ViewHolder(binding.root) {
            private val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
            fun bind(item: SampleEntity) {
                binding.txtId.text = item.personLabel?.takeIf { it.isNotBlank() } ?: item.id
                binding.txtMeta.text = buildString {
                    append(item.id)
                    append(" · ")
                    append(fmt.format(Date(item.capturedAt)))
                    if (!item.personNotes.isNullOrBlank()) append(" · ").append(item.personNotes)
                    if (!item.featureTags.isNullOrBlank()) append("\n").append(item.featureTags)
                }
                binding.btnAddCompare.visibility = View.GONE
            }
        }
    }
}
