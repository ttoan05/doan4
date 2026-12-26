package com.example.homeservice.ui.admin

import android.content.res.ColorStateList
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.homeservice.R
import com.example.homeservice.data.model.ProviderVerificationItem
import com.example.homeservice.databinding.DialogAdminNoteActionBinding
import com.example.homeservice.databinding.FragmentAdminProvidersBinding
import com.example.homeservice.utils.Constants
import com.example.homeservice.utils.UiState
import com.google.android.material.bottomsheet.BottomSheetDialog
import kotlinx.coroutines.launch

class AdminProvidersFragment : Fragment() {

    private var _binding: FragmentAdminProvidersBinding? = null
    private val binding get() = _binding!!
    private val mainActivity get() = requireActivity() as AdminMainActivity

    private lateinit var adapter: AdminProviderAdapter
    private var allItems: List<ProviderVerificationItem> = emptyList()
    private var currentFilter: String? = null

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentAdminProvidersBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        adapter = AdminProviderAdapter(
            onApprove = { item -> showReviewDialog(item, Constants.VERIFICATION_APPROVED) },
            onReject = { item -> showReviewDialog(item, Constants.VERIFICATION_REJECTED) }
        )
        binding.rvProviders.layoutManager = LinearLayoutManager(requireContext())
        binding.rvProviders.adapter = adapter

        binding.etSearch.doAfterTextChanged { applySearch() }

        binding.chipGroupStatus.setOnCheckedStateChangeListener { _, checkedIds ->
            currentFilter = when (checkedIds.firstOrNull()) {
                R.id.chipPending -> Constants.VERIFICATION_PENDING
                R.id.chipApproved -> Constants.VERIFICATION_APPROVED
                R.id.chipRejected -> Constants.VERIFICATION_REJECTED
                else -> null
            }
            mainActivity.adminViewModel.loadProviderVerifications(currentFilter)
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                mainActivity.adminViewModel.providersState.collect { state ->
                    when (state) {
                        is UiState.Loading -> {
                            binding.progressBar.visibility = View.VISIBLE
                            binding.tvEmpty.visibility = View.GONE
                        }
                        is UiState.Success -> {
                            binding.progressBar.visibility = View.GONE
                            allItems = state.data
                            applySearch()
                        }
                        is UiState.Empty -> {
                            binding.progressBar.visibility = View.GONE
                            allItems = emptyList()
                            adapter.submitList(emptyList())
                            binding.tvEmpty.visibility = View.VISIBLE
                            binding.tvEmpty.text = "Không có hồ sơ thợ nào phù hợp."
                        }
                        is UiState.Error -> {
                            binding.progressBar.visibility = View.GONE
                            binding.tvEmpty.visibility = View.VISIBLE
                            binding.tvEmpty.text = state.message
                        }
                        else -> Unit
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        mainActivity.adminViewModel.loadProviderVerifications(currentFilter)
    }

    private fun applySearch() {
        val query = binding.etSearch.text?.toString()?.trim()?.lowercase().orEmpty()
        val filtered = if (query.isEmpty()) {
            allItems
        } else {
            allItems.filter { item ->
                val haystack = listOf(
                    item.user?.fullName.orEmpty(),
                    item.user?.email.orEmpty(),
                    item.user?.phone.orEmpty(),
                    item.profile.bio,
                    item.profile.skills.joinToString(" ")
                ).joinToString(" ").lowercase()
                haystack.contains(query)
            }
        }
        adapter.submitList(filtered)
        binding.tvEmpty.visibility = if (filtered.isEmpty()) View.VISIBLE else View.GONE
    }

    private fun showReviewDialog(item: ProviderVerificationItem, decision: String) {
        val ctx = requireContext()
        val isApprove = decision == Constants.VERIFICATION_APPROVED
        val name = item.user?.fullName?.ifBlank { item.profile.providerId } ?: item.profile.providerId

        val dialog = BottomSheetDialog(ctx)
        val nb = DialogAdminNoteActionBinding.inflate(layoutInflater)
        dialog.setContentView(nb.root)

        nb.tvActionTitle.text = if (isApprove) "Duyệt hồ sơ thợ" else "Từ chối hồ sơ thợ"
        nb.tvActionMessage.visibility = View.VISIBLE
        nb.tvActionMessage.text = if (isApprove) {
            "Xác nhận duyệt hồ sơ của \"$name\" để thợ có thể bắt đầu nhận đơn."
        } else {
            "Vui lòng nhập rõ lý do từ chối hồ sơ của \"$name\" để thợ biết cần bổ sung."
        }
        nb.tilNote.hint = if (isApprove) "Ghi chú duyệt (tùy chọn)" else "Lý do từ chối *"
        nb.btnConfirm.text = if (isApprove) "Duyệt hồ sơ" else "Từ chối"
        nb.btnConfirm.backgroundTintList = ColorStateList.valueOf(
            ContextCompat.getColor(ctx, if (isApprove) R.color.secondary else R.color.error)
        )

        nb.btnCancel.setOnClickListener { dialog.dismiss() }
        nb.btnConfirm.setOnClickListener {
            val note = nb.etNote.text?.toString()?.trim().orEmpty()
            if (!isApprove && note.length < 3) {
                nb.tilNote.error = "Vui lòng nhập lý do từ chối (tối thiểu 3 ký tự)."
                return@setOnClickListener
            }
            mainActivity.adminViewModel.reviewProvider(item.profile.providerId, decision, note, currentFilter)
            dialog.dismiss()
        }
        dialog.show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
