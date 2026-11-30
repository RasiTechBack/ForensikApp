package id.rasi.forenprint.ui.register

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import id.rasi.forenprint.R
import id.rasi.forenprint.data.model.EngineResult
import id.rasi.forenprint.data.model.FingerPosition
import id.rasi.forenprint.databinding.FragmentRegisterBinding
import id.rasi.forenprint.util.FingerLabels
import id.rasi.forenprint.util.appContainer
import kotlinx.coroutines.launch
import java.util.UUID

class RegisterFragment : Fragment() {
    private var _binding: FragmentRegisterBinding? = null
    private val binding get() = _binding!!
    private lateinit var fingers: List<FingerPosition>

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentRegisterBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.edtId.setText("SUB-" + UUID.randomUUID().toString().take(8).uppercase())
        fingers = FingerLabels.all()
        binding.spinnerFinger.adapter = ArrayAdapter(
            requireContext(),
            android.R.layout.simple_spinner_dropdown_item,
            fingers.map { FingerLabels.label(requireContext(), it) }
        )
        refreshPhotoStatus()
        binding.btnSave.setOnClickListener { save() }
    }

    private fun refreshPhotoStatus() {
        viewLifecycleOwner.lifecycleScope.launch {
            val samples = appContainer().sampleRepository.getAll()
            val recent = samples.take(2)
            binding.txtLinkedCount.text = getString(R.string.register_linked_count, samples.size)
            binding.txtPhotoStatus.text = if (recent.isNotEmpty()) {
                getString(R.string.register_photo_hint) + " " +
                    recent.joinToString { it.id }
            } else {
                getString(R.string.register_photo_hint)
            }
        }
    }

    private fun save() {
        if (!binding.chkConsent.isChecked) {
            Toast.makeText(requireContext(), R.string.register_consent_required, Toast.LENGTH_SHORT).show()
            return
        }
        viewLifecycleOwner.lifecycleScope.launch {
            val c = appContainer()
            val samples = c.sampleRepository.getAll()
            val photo = samples.firstOrNull { !it.isSynthetic } ?: samples.firstOrNull()
            if (photo == null) {
                Toast.makeText(requireContext(), R.string.error_save, Toast.LENGTH_SHORT).show()
                return@launch
            }
            when (val consent = c.consentRepository.grant("edukasi_pemeriksaan_lokal")) {
                is EngineResult.Ok -> {
                    val subject = c.consentRepository.createSubject(
                        consent.value,
                        binding.edtLabel.text?.toString()
                    )
                    val finger = fingers[binding.spinnerFinger.selectedItemPosition]
                    val updated = photo.copy(subjectId = subject.id, fingerPosition = finger)
                    c.database.sampleDao().upsert(updated)
                    Toast.makeText(requireContext(), R.string.register_saved, Toast.LENGTH_SHORT).show()
                    refreshPhotoStatus()
                }
                is EngineResult.Err -> Toast.makeText(requireContext(), R.string.error_save, Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
