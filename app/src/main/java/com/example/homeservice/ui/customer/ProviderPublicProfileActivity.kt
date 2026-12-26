package com.example.homeservice.ui.customer

import com.example.homeservice.utils.EdgeToEdgeUtils
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.EditText
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.homeservice.data.repository.CustomerRepository
import com.example.homeservice.databinding.ActivityProviderPublicProfileBinding
import com.example.homeservice.utils.Constants
import com.example.homeservice.utils.ImageLoader
import com.example.homeservice.utils.UiState
import com.example.homeservice.viewmodel.CustomerViewModel
import kotlinx.coroutines.launch

class ProviderPublicProfileActivity : AppCompatActivity() {

    private lateinit var binding: ActivityProviderPublicProfileBinding
    private val viewModel: CustomerViewModel by viewModels()
    private val repository = CustomerRepository()
    private lateinit var reviewAdapter: ReviewAdapter
    private var providerName: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityProviderPublicProfileBinding.inflate(layoutInflater)
        setContentView(binding.root)
        EdgeToEdgeUtils.applyToolbarAndBottomInsets(binding.root, binding.toolbar)

        binding.toolbar.setNavigationOnClickListener { finish() }

        val providerId = intent.getStringExtra(Constants.EXTRA_PROVIDER_ID).orEmpty()
        if (providerId.isBlank()) {
            finish()
            return
        }

        reviewAdapter = ReviewAdapter()
        binding.rvReviews.layoutManager = LinearLayoutManager(this)
        binding.rvReviews.adapter = reviewAdapter

        val serviceId = intent.getStringExtra(Constants.EXTRA_SERVICE_ID).orEmpty()
        val serviceName = intent.getStringExtra(Constants.EXTRA_SERVICE_NAME).orEmpty()
        val categoryId = intent.getStringExtra(Constants.EXTRA_CATEGORY_ID).orEmpty()
        val categoryName = intent.getStringExtra(Constants.EXTRA_CATEGORY_NAME).orEmpty()
        val basePrice = intent.getDoubleExtra(Constants.EXTRA_BASE_PRICE, 0.0)

        if (serviceId.isNotBlank()) {
            binding.bottomBookBar.visibility = View.VISIBLE
            binding.btnBookWithProvider.setOnClickListener {
                startActivity(Intent(this, CreateBookingActivity::class.java).apply {
                    putExtra(Constants.EXTRA_SERVICE_ID, serviceId)
                    putExtra(Constants.EXTRA_SERVICE_NAME, serviceName)
                    putExtra(Constants.EXTRA_CATEGORY_ID, categoryId)
                    putExtra(Constants.EXTRA_CATEGORY_NAME, categoryName)
                    putExtra(Constants.EXTRA_BASE_PRICE, basePrice)
                    putExtra(Constants.EXTRA_PROVIDER_ID, providerId)
                    putExtra(Constants.EXTRA_PROVIDER_NAME, providerName)
                })
            }
        }

        binding.btnReportProvider.setOnClickListener {
            val input = EditText(this).apply {
                hint = "Nhập lý do báo cáo thợ..."
                minLines = 2
            }
            AlertDialog.Builder(this)
                .setTitle("Báo cáo thợ")
                .setView(input)
                .setNegativeButton("Hủy", null)
                .setPositiveButton("Gửi") { _, _ ->
                    lifecycleScope.launch {
                        repository.submitReport("PROVIDER", providerId, input.text?.toString().orEmpty())
                            .onSuccess {
                                Toast.makeText(this@ProviderPublicProfileActivity, "Đã gửi báo cáo đến Admin.", Toast.LENGTH_SHORT).show()
                            }
                            .onFailure {
                                Toast.makeText(this@ProviderPublicProfileActivity, it.message, Toast.LENGTH_LONG).show()
                            }
                    }
                }
                .show()
        }

        observeData()
        viewModel.loadProviderPublicProfile(providerId)
        viewModel.loadProviderReviews(providerId)
    }

    private fun observeData() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.providerDetailState.collect { state ->
                        when (state) {
                            is UiState.Loading -> binding.progressBar.visibility = View.VISIBLE
                            is UiState.Success -> {
                                binding.progressBar.visibility = View.GONE
                                val p = state.data
                                providerName = p.fullName
                                binding.tvProviderName.text = p.fullName
                                binding.tvAvatarInitial.text = p.fullName.trim().firstOrNull()?.uppercase() ?: "T"
                                ImageLoader.load(
                                    imageView = binding.ivAvatar,
                                    url = p.avatarUrl,
                                    fallbackRes = null,
                                    maxSizePx = 300,
                                    fallbackView = binding.tvAvatarInitial
                                )
                                binding.tvAvailability.text = if (p.isAvailable) "Đang sẵn sàng nhận việc" else "Tạm ngưng nhận việc"
                                binding.tvRating.text = String.format("★ %.1f / 5.0 (%d đánh giá)", p.ratingAvg, p.ratingCount)
                                binding.tvBio.text = p.bio.ifBlank { "Thợ đã được kiểm duyệt trên HomeService." }
                                binding.tvSkills.text = if (p.skills.isNotEmpty()) {
                                    "Kỹ năng: ${p.skills.joinToString(", ")}"
                                } else {
                                    "Kỹ năng: Chưa cập nhật"
                                }
                            }
                            is UiState.Error -> {
                                binding.progressBar.visibility = View.GONE
                                Toast.makeText(this@ProviderPublicProfileActivity, state.message, Toast.LENGTH_LONG).show()
                            }
                            else -> Unit
                        }
                    }
                }
                launch {
                    viewModel.reviewsState.collect { state ->
                        when (state) {
                            is UiState.Success -> {
                                binding.tvEmptyReviews.visibility = View.GONE
                                reviewAdapter.submitList(state.data)
                            }
                            is UiState.Empty -> {
                                binding.tvEmptyReviews.visibility = View.VISIBLE
                                reviewAdapter.submitList(emptyList())
                            }
                            is UiState.Error -> {
                                binding.tvEmptyReviews.text = state.message
                                binding.tvEmptyReviews.visibility = View.VISIBLE
                            }
                            else -> Unit
                        }
                    }
                }
            }
        }
    }
}
