package id.rasi.forenprint.ui.archive

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import androidx.core.os.bundleOf
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import id.rasi.forenprint.R
import id.rasi.forenprint.data.db.SampleEntity
import id.rasi.forenprint.data.model.FingerPosition
import id.rasi.forenprint.databinding.FragmentArchiveBinding
import id.rasi.forenprint.databinding.ItemArchiveBinding
import id.rasi.forenprint.util.FingerLabels
import id.rasi.forenprint.util.appContainer
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ArchiveFragment : Fragment() {
    private var _binding: FragmentArchiveBinding? = null
    private val binding get() = _binding!!
    private val adapter = ArchiveAdapter { sample ->
        findNavController().navigate(
            R.id.inspectFragment,
            bundleOf("sampleId" to sample.id)
        )
    }
    private var fingerFilter: FingerPosition? = null

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentArchiveBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.recyclerArchive.layoutManager = LinearLayoutManager(requireContext())
        binding.recyclerArchive.adapter = adapter
        val fingers = listOf(null) + FingerLabels.all()
        binding.spinnerFingerFilter.adapter = ArrayAdapter(
            requireContext(),
            android.R.layout.simple_spinner_dropdown_item,
            fingers.map { if (it == null) getString(R.string.archive_filter_all) else FingerLabels.label(requireContext(), it) }
        )
        binding.spinnerFingerFilter.setOnItemSelectedListener(object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: View?, position: Int, id: Long) {
                fingerFilter = fingers[position]
                reload()
            }
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) {}
        })
        binding.edtSearch.doAfterTextChanged { reload() }
        viewLifecycleOwner.lifecycleScope.launch {
            appContainer().archiveRepository.observeSamples().collectLatest { reload() }
        }
    }

    private fun reload() {
        viewLifecycleOwner.lifecycleScope.launch {
            val q = binding.edtSearch.text?.toString().orEmpty()
            val items = appContainer().archiveRepository.search(q, fingerFilter).filter { !it.isSynthetic }
            adapter.submit(items)
            binding.txtEmpty.visibility = if (items.isEmpty()) View.VISIBLE else View.GONE
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private class ArchiveAdapter(
        private val onClick: (SampleEntity) -> Unit
    ) : RecyclerView.Adapter<ArchiveAdapter.VH>() {
        private val items = mutableListOf<SampleEntity>()
        private val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
        fun submit(data: List<SampleEntity>) {
            items.clear(); items.addAll(data); notifyDataSetChanged()
        }
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val binding = ItemArchiveBinding.inflate(LayoutInflater.from(parent.context), parent, false)
            return VH(binding)
        }
        override fun getItemCount() = items.size
        override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(items[position])
        inner class VH(private val binding: ItemArchiveBinding) : RecyclerView.ViewHolder(binding.root) {
            fun bind(item: SampleEntity) {
                binding.txtId.text = item.id
                binding.txtMeta.text = "${item.fingerPosition} · ${fmt.format(Date(item.capturedAt))} · ${item.width}x${item.height}"
                binding.txtSynthetic.visibility = View.GONE
                binding.root.setOnClickListener { onClick(item) }
            }
        }
    }
}
