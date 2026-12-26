package com.example.homeservice.ui.customer

import com.example.homeservice.utils.EdgeToEdgeUtils
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.homeservice.R
import com.example.homeservice.data.model.ServiceItem
import com.example.homeservice.data.repository.CustomerRepository
import com.example.homeservice.databinding.ActivityServiceDetailBinding
import com.example.homeservice.utils.Constants
import com.example.homeservice.utils.FormatUtils
import com.example.homeservice.utils.ImageDefaults
import com.example.homeservice.utils.ImageLoader
import com.example.homeservice.utils.UiState
import com.example.homeservice.viewmodel.CustomerViewModel
import kotlinx.coroutines.launch

class ServiceDetailActivity : AppCompatActivity() {

    private lateinit var binding: ActivityServiceDetailBinding
    private val viewModel: CustomerViewModel by viewModels()
    private val repository = CustomerRepository()

    private var currentService: ServiceItem? = null
    private var isFavorite = false
    private lateinit var providerAdapter: ProviderAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityServiceDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)
        EdgeToEdgeUtils.applyToolbarAndBottomInsets(binding.root, binding.toolbar)

        binding.toolbar.setNavigationOnClickListener { finish() }

        val serviceId = intent.getStringExtra(Constants.EXTRA_SERVICE_ID).orEmpty()
        if (serviceId.isBlank()) {
            Toast.makeText(this, "Không tìm thấy dịch vụ.", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        providerAdapter = ProviderAdapter { provider ->
            val service = currentService
            startActivity(Intent(this, ProviderPublicProfileActivity::class.java).apply {
                putExtra(Constants.EXTRA_PROVIDER_ID, provider.providerId)
                if (service != null) {
                    putExtra(Constants.EXTRA_SERVICE_ID, service.id)
                    putExtra(Constants.EXTRA_SERVICE_NAME, service.name)
                    putExtra(Constants.EXTRA_CATEGORY_ID, service.categoryId)
                    putExtra(Constants.EXTRA_CATEGORY_NAME, service.categoryName)
                    putExtra(Constants.EXTRA_BASE_PRICE, service.basePrice)
                }
            })
        }
        binding.rvProviders.layoutManager = LinearLayoutManager(this)
        binding.rvProviders.adapter = providerAdapter

        binding.btnFavorite.setOnClickListener {
            lifecycleScope.launch {
                repository.toggleFavoriteService(serviceId)
                    .onSuccess { nowFav ->
                        isFavorite = nowFav
                        updateFavoriteIcon()
                        Toast.makeText(
                            this@ServiceDetailActivity,
                            if (nowFav) "Đã lưu vào Yêu thích" else "Đã bỏ khỏi Yêu thích",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                    .onFailure {
                        Toast.makeText(this@ServiceDetailActivity, it.message, Toast.LENGTH_SHORT).show()
                    }
            }
        }

        lifecycleScope.launch {
            repository.getCurrentUser().onSuccess { user ->
                isFavorite = user.favoriteServiceIds.contains(serviceId)
                updateFavoriteIcon()
            }
        }

        binding.btnBookService.setOnClickListener {
            val service = currentService ?: return@setOnClickListener
            startActivity(Intent(this, CreateBookingActivity::class.java).apply {
                putExtra(Constants.EXTRA_SERVICE_ID, service.id)
                putExtra(Constants.EXTRA_SERVICE_NAME, service.name)
                putExtra(Constants.EXTRA_CATEGORY_ID, service.categoryId)
                putExtra(Constants.EXTRA_CATEGORY_NAME, service.categoryName)
                putExtra(Constants.EXTRA_BASE_PRICE, service.basePrice)
            })
        }

        observeData()
        viewModel.loadServiceDetail(serviceId)
        viewModel.loadProvidersForService(serviceId)
    }

    private fun updateFavoriteIcon() {
        val iconRes = if (isFavorite) R.drawable.ic_heart_filled else R.drawable.ic_heart_outline
        binding.btnFavorite.setImageResource(iconRes)
    }

    private fun observeData() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.serviceDetailState.collect { state ->
                        when (state) {
                            is UiState.Loading -> binding.progressBar.visibility = View.VISIBLE
                            is UiState.Success -> {
                                binding.progressBar.visibility = View.GONE
                                currentService = state.data
                                binding.tvCategory.text = state.data.categoryName.ifBlank { "Dịch vụ tại nhà" }
                                binding.tvServiceName.text = state.data.name
                                binding.tvPrice.text = "Giá tham khảo: ${FormatUtils.formatCurrency(state.data.basePrice)}"
                                binding.tvDescription.text = state.data.description.ifBlank { "Chưa có mô tả chi tiết." }
                                val url = state.data.imageUrl.ifBlank {
                                    ImageDefaults.serviceUrl(state.data.name, state.data.categoryName)
                                }
                                ImageLoader.load(
                                    imageView = binding.ivServiceHero,
                                    url = url,
                                    fallbackRes = ImageDefaults.serviceDrawable(state.data.name, state.data.categoryName),
                                    maxSizePx = 960
                                )
                            }
                            is UiState.Error -> {
                                binding.progressBar.visibility = View.GONE
                                Toast.makeText(this@ServiceDetailActivity, state.message, Toast.LENGTH_LONG).show()
                            }
                            else -> Unit
                        }
                    }
                }
                launch {
                    viewModel.providersState.collect { state ->
                        when (state) {
                            is UiState.Success -> {
                                binding.tvEmptyProviders.visibility = View.GONE
                                providerAdapter.submitList(state.data)
                            }
                            is UiState.Empty -> {
                                binding.tvEmptyProviders.visibility = View.VISIBLE
                                providerAdapter.submitList(emptyList())
                            }
                            is UiState.Error -> {
                                binding.tvEmptyProviders.text = state.message
                                binding.tvEmptyProviders.visibility = View.VISIBLE
                            }
                            else -> Unit
                        }
                    }
                }
            }
        }
    }
}
