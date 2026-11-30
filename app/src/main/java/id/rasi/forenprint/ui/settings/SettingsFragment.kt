package id.rasi.forenprint.ui.settings

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import id.rasi.forenprint.databinding.FragmentSettingsBinding
import id.rasi.forenprint.util.appContainer

class SettingsFragment : Fragment() {
    private var _binding: FragmentSettingsBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentSettingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val settings = appContainer().settingsRepository
        binding.switchAi.isChecked = settings.isAiEnabled()
        binding.switchAi.setOnCheckedChangeListener { _, checked -> settings.setAiEnabled(checked) }
        binding.txtEngineInfo.text = buildString {
            appendLine("Capture: CameraX (bukan pemindai biometrik)")
            appendLine("Enhancement: ${appContainer().enhancementEngine.engineVersion}")
            appendLine("Comparison: ${appContainer().comparisonEngine.engineVersion}")
            appendLine("Contactless SDK: tidak terintegrasi")
            appendLine("SourceAFIS adapter: stub/inconclusive")
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
