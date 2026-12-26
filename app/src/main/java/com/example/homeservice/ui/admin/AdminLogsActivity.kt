package com.example.homeservice.ui.admin

import com.example.homeservice.utils.EdgeToEdgeUtils
import android.os.Bundle
import android.view.View
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.homeservice.databinding.ActivityAdminLogsBinding
import com.example.homeservice.utils.UiState
import com.example.homeservice.viewmodel.AdminViewModel
import kotlinx.coroutines.launch

class AdminLogsActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAdminLogsBinding
    private val viewModel: AdminViewModel by viewModels()
    private lateinit var adapter: AdminLogAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAdminLogsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        EdgeToEdgeUtils.applyToolbarAndBottomInsets(binding.root, binding.toolbar)

        binding.toolbar.setNavigationOnClickListener { finish() }

        adapter = AdminLogAdapter()
        binding.rvLogs.layoutManager = LinearLayoutManager(this)
        binding.rvLogs.adapter = adapter

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.logsState.collect { state ->
                    when (state) {
                        is UiState.Loading -> {
                            binding.progressBar.visibility = View.VISIBLE
                            binding.tvEmpty.visibility = View.GONE
                        }
                        is UiState.Success -> {
                            binding.progressBar.visibility = View.GONE
                            binding.tvEmpty.visibility = View.GONE
                            adapter.submitList(state.data)
                        }
                        is UiState.Empty -> {
                            binding.progressBar.visibility = View.GONE
                            binding.tvEmpty.visibility = View.VISIBLE
                            binding.tvEmpty.text = "Chưa có nhật ký thao tác nào."
                            adapter.submitList(emptyList())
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

        viewModel.loadAdminLogs()
    }
}
