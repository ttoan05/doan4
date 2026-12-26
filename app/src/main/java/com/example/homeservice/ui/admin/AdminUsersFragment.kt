package com.example.homeservice.ui.admin

import android.content.res.ColorStateList
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.homeservice.R
import com.example.homeservice.data.model.User
import com.example.homeservice.databinding.DialogAdminNoteActionBinding
import com.example.homeservice.databinding.FragmentAdminUsersBinding
import com.example.homeservice.utils.Constants
import com.example.homeservice.utils.UiState
import com.google.android.material.bottomsheet.BottomSheetDialog
import kotlinx.coroutines.launch

class AdminUsersFragment : Fragment() {

    private var _binding: FragmentAdminUsersBinding? = null
    private val binding get() = _binding!!
    private val mainActivity get() = requireActivity() as AdminMainActivity

    private lateinit var adapter: AdminUserAdapter
    private var allUsers: List<User> = emptyList()
    private var roleFilter: String? = null

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentAdminUsersBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        adapter = AdminUserAdapter(
            currentAdminUid = mainActivity.adminViewModel.currentUid(),
            onToggleLock = { user -> showLockDialog(user) }
        )
        binding.rvUsers.layoutManager = LinearLayoutManager(requireContext())
        binding.rvUsers.adapter = adapter

        binding.etSearch.doAfterTextChanged { applySearch() }

        binding.chipGroupRole.setOnCheckedStateChangeListener { _, checkedIds ->
            roleFilter = when (checkedIds.firstOrNull()) {
                R.id.chipCustomer -> Constants.ROLE_CUSTOMER
                R.id.chipProvider -> Constants.ROLE_PROVIDER
                R.id.chipAdmin -> Constants.ROLE_ADMIN
                else -> null
            }
            mainActivity.adminViewModel.loadUsers(roleFilter)
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                mainActivity.adminViewModel.usersState.collect { state ->
                    when (state) {
                        is UiState.Loading -> {
                            binding.progressBar.visibility = View.VISIBLE
                            binding.tvEmpty.visibility = View.GONE
                        }
                        is UiState.Success -> {
                            binding.progressBar.visibility = View.GONE
                            allUsers = state.data
                            applySearch()
                        }
                        is UiState.Empty -> {
                            binding.progressBar.visibility = View.GONE
                            allUsers = emptyList()
                            adapter.submitList(emptyList())
                            binding.tvEmpty.visibility = View.VISIBLE
                            binding.tvEmpty.text = "Không tìm thấy người dùng nào."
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
        mainActivity.adminViewModel.loadUsers(roleFilter)
    }

    private fun applySearch() {
        val query = binding.etSearch.text?.toString()?.trim()?.lowercase().orEmpty()
        val filtered = if (query.isEmpty()) {
            allUsers
        } else {
            allUsers.filter { user ->
                listOf(user.fullName, user.email, user.phone, user.uid)
                    .joinToString(" ").lowercase().contains(query)
            }
        }
        adapter.submitList(filtered)
        binding.tvEmpty.visibility = if (filtered.isEmpty()) View.VISIBLE else View.GONE
    }

    private fun showLockDialog(user: User) {
        val ctx = requireContext()
        val currentlyLocked = user.accountStatus == Constants.ACCOUNT_LOCKED
        val newStatus = if (currentlyLocked) Constants.ACCOUNT_ACTIVE else Constants.ACCOUNT_LOCKED

        val dialog = BottomSheetDialog(ctx)
        val nb = DialogAdminNoteActionBinding.inflate(layoutInflater)
        dialog.setContentView(nb.root)

        val displayName = user.fullName.ifBlank { user.email.ifBlank { user.uid } }
        nb.tvActionTitle.text = if (currentlyLocked) "Mở khóa tài khoản" else "Khóa tài khoản"
        nb.tvActionMessage.visibility = View.VISIBLE
        nb.tvActionMessage.text = if (currentlyLocked) {
            "Tài khoản \"$displayName\" sẽ có thể đăng nhập lại bình thường."
        } else {
            "Tài khoản \"$displayName\" sẽ bị chặn đăng nhập cho đến khi được mở khóa."
        }
        nb.tilNote.hint = if (currentlyLocked) "Ghi chú mở khóa (tùy chọn)" else "Lý do khóa tài khoản"
        nb.btnConfirm.text = if (currentlyLocked) "Mở khóa" else "Khóa tài khoản"
        nb.btnConfirm.backgroundTintList = ColorStateList.valueOf(
            ContextCompat.getColor(ctx, if (currentlyLocked) R.color.secondary else R.color.error)
        )

        nb.btnCancel.setOnClickListener { dialog.dismiss() }
        nb.btnConfirm.setOnClickListener {
            mainActivity.adminViewModel.setUserAccountStatus(user.uid, newStatus, nb.etNote.text?.toString().orEmpty(), roleFilter)
            dialog.dismiss()
        }
        dialog.show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
