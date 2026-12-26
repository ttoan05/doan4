package com.example.homeservice.ui.admin

import com.example.homeservice.utils.EdgeToEdgeUtils
import android.content.res.ColorStateList
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.homeservice.R
import com.example.homeservice.data.model.Complaint
import com.example.homeservice.data.model.Report
import com.example.homeservice.databinding.ActivityAdminSupportBinding
import com.example.homeservice.databinding.DialogAdminSupportDetailBinding
import com.example.homeservice.utils.FormatUtils
import com.example.homeservice.utils.UiState
import com.example.homeservice.viewmodel.AdminViewModel
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.tabs.TabLayout
import kotlinx.coroutines.launch

class AdminSupportActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAdminSupportBinding
    private val viewModel: AdminViewModel by viewModels()

    private lateinit var complaintAdapter: AdminComplaintAdapter
    private lateinit var reportAdapter: AdminReportAdapter
    private var isComplaintTab = true
    private var statusFilter: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAdminSupportBinding.inflate(layoutInflater)
        setContentView(binding.root)
        EdgeToEdgeUtils.applyToolbarAndBottomInsets(binding.root, binding.toolbar)

        binding.toolbar.setNavigationOnClickListener { finish() }

        complaintAdapter = AdminComplaintAdapter { complaint -> showComplaintDialog(complaint) }
        reportAdapter = AdminReportAdapter { report -> showReportDialog(report) }

        binding.rvItems.layoutManager = LinearLayoutManager(this)
        binding.rvItems.adapter = complaintAdapter

        binding.tabLayout.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab) {
                isComplaintTab = tab.position == 0
                binding.chipRejected.text = if (isComplaintTab) "Từ chối" else "Bỏ qua"
                binding.rvItems.adapter = if (isComplaintTab) complaintAdapter else reportAdapter
                statusFilter = resolveStatusFilter(binding.chipGroupFilter.checkedChipId)
                loadCurrent()
            }
            override fun onTabUnselected(tab: TabLayout.Tab) = Unit
            override fun onTabReselected(tab: TabLayout.Tab) = Unit
        })

        binding.chipGroupFilter.setOnCheckedStateChangeListener { _, checkedIds ->
            statusFilter = resolveStatusFilter(checkedIds.firstOrNull())
            loadCurrent()
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.complaintsState.collect { state ->
                        if (state is UiState.Success) complaintAdapter.submitList(state.data)
                        else if (state is UiState.Empty) complaintAdapter.submitList(emptyList())
                        if (isComplaintTab) renderState(state)
                    }
                }
                launch {
                    viewModel.reportsState.collect { state ->
                        if (state is UiState.Success) reportAdapter.submitList(state.data)
                        else if (state is UiState.Empty) reportAdapter.submitList(emptyList())
                        if (!isComplaintTab) renderState(state)
                    }
                }
                launch {
                    viewModel.actionMessage.collect { event ->
                        event?.let { (_, msg) ->
                            Toast.makeText(this@AdminSupportActivity, msg, Toast.LENGTH_SHORT).show()
                            viewModel.clearActionMessage()
                        }
                    }
                }
            }
        }

        loadCurrent()
    }

    private fun resolveStatusFilter(chipId: Int?): String? = when (chipId) {
        R.id.chipOpen -> "OPEN"
        R.id.chipResolved -> "RESOLVED"
        R.id.chipRejected -> if (isComplaintTab) "REJECTED" else "DISMISSED"
        else -> null
    }

    private fun loadCurrent() {
        if (isComplaintTab) viewModel.loadComplaints(statusFilter) else viewModel.loadReports(statusFilter)
    }

    private fun renderState(state: UiState<*>) {
        when (state) {
            is UiState.Loading -> {
                binding.progressBar.visibility = View.VISIBLE
                binding.tvEmpty.visibility = View.GONE
            }
            is UiState.Success -> {
                binding.progressBar.visibility = View.GONE
                binding.tvEmpty.visibility = View.GONE
            }
            is UiState.Empty -> {
                binding.progressBar.visibility = View.GONE
                binding.tvEmpty.visibility = View.VISIBLE
                binding.tvEmpty.text = "Không có dữ liệu phù hợp."
            }
            is UiState.Error -> {
                binding.progressBar.visibility = View.GONE
                binding.tvEmpty.visibility = View.VISIBLE
                binding.tvEmpty.text = state.message
            }
            else -> Unit
        }
    }

    private fun applySupportStatusPill(view: android.widget.TextView, status: String) {
        val (label, bg, fg) = when (status.uppercase()) {
            "RESOLVED" -> Triple("Đã xử lý", R.color.status_completed_bg, R.color.status_completed_fg)
            "REJECTED" -> Triple("Từ chối", R.color.status_cancelled_bg, R.color.status_cancelled_fg)
            "DISMISSED" -> Triple("Bỏ qua", R.color.surface_variant, R.color.on_surface_variant)
            else -> Triple("Đang mở", R.color.status_pending_bg, R.color.status_pending_fg)
        }
        view.text = label
        view.backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(this, bg))
        view.setTextColor(ContextCompat.getColor(this, fg))
    }

    private fun showComplaintDialog(complaint: Complaint) {
        val dialog = BottomSheetDialog(this)
        val db = DialogAdminSupportDetailBinding.inflate(layoutInflater)
        dialog.setContentView(db.root)

        db.tvDialogTitle.text = "Xử lý khiếu nại"
        applySupportStatusPill(db.tvStatus, complaint.status)
        db.tvMetaPrimary.text = "Mã đơn: ${complaint.bookingId.ifBlank { "—" }}"
        db.tvMetaSecondary.text = "Khách hàng: ${complaint.customerId.ifBlank { "—" }} · ${FormatUtils.formatTimestamp(complaint.createdAt)}"
        db.tvContentLabel.text = "Nội dung khiếu nại"
        db.tvContent.text = complaint.content.ifBlank { "Không có nội dung." }
        db.tilResolution.hint = "Hướng giải quyết cho khách hàng"
        db.etResolution.setText(complaint.resolution)
        db.btnNegativeAction.text = "Từ chối"
        db.btnPositiveAction.text = "Đã xử lý"

        db.btnNegativeAction.setOnClickListener {
            viewModel.resolveComplaint(complaint, "REJECTED", db.etResolution.text?.toString().orEmpty(), statusFilter)
            dialog.dismiss()
        }
        db.btnPositiveAction.setOnClickListener {
            viewModel.resolveComplaint(complaint, "RESOLVED", db.etResolution.text?.toString().orEmpty(), statusFilter)
            dialog.dismiss()
        }
        db.btnClose.setOnClickListener { dialog.dismiss() }
        dialog.show()
    }

    private fun showReportDialog(report: Report) {
        val dialog = BottomSheetDialog(this)
        val db = DialogAdminSupportDetailBinding.inflate(layoutInflater)
        dialog.setContentView(db.root)

        db.tvDialogTitle.text = "Xử lý báo cáo vi phạm"
        applySupportStatusPill(db.tvStatus, report.status)
        db.tvMetaPrimary.text = "Đối tượng (${report.targetType}): ${report.targetId.ifBlank { "—" }}"
        db.tvMetaSecondary.text = "Người báo cáo (${report.reporterRole}) · ${FormatUtils.formatTimestamp(report.createdAt)}"
        db.tvContentLabel.text = "Lý do báo cáo"
        db.tvContent.text = report.reason.ifBlank { "Không có lý do." }
        db.tilResolution.hint = "Ghi chú xử lý của Admin"
        db.etResolution.setText(report.adminNote)
        db.btnNegativeAction.text = "Bỏ qua"
        db.btnPositiveAction.text = "Đã xử lý"

        db.btnNegativeAction.setOnClickListener {
            viewModel.resolveReport(report, "DISMISSED", db.etResolution.text?.toString().orEmpty(), statusFilter)
            dialog.dismiss()
        }
        db.btnPositiveAction.setOnClickListener {
            viewModel.resolveReport(report, "RESOLVED", db.etResolution.text?.toString().orEmpty(), statusFilter)
            dialog.dismiss()
        }
        db.btnClose.setOnClickListener { dialog.dismiss() }
        dialog.show()
    }
}
