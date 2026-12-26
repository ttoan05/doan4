package com.example.homeservice.ui.customer

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.homeservice.R
import com.example.homeservice.databinding.FragmentCustomerHomeBinding
import com.example.homeservice.utils.Constants
import com.example.homeservice.utils.ImageDefaults
import com.example.homeservice.utils.ImageLoader
import com.example.homeservice.utils.UiState
import com.example.homeservice.viewmodel.CustomerViewModel
import kotlinx.coroutines.launch

class CustomerHomeFragment : Fragment() {

    private var _binding: FragmentCustomerHomeBinding? = null
    private val binding get() = _binding!!
    private val viewModel: CustomerViewModel by viewModels()

    private lateinit var promotionAdapter: PromotionAdapter
    private lateinit var categoryAdapter: CategoryAdapter
    private lateinit var serviceAdapter: ServiceAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentCustomerHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        promotionAdapter = PromotionAdapter(
            onClick = { promo, isSaved ->
                PromotionDetailDialog.show(
                    context = requireContext(),
                    promo = promo,
                    isSaved = isSaved,
                    onSave = { viewModel.savePromoCode(promo.code) },
                    onOpenVouchers = {
                        startActivity(Intent(requireContext(), VouchersActivity::class.java))
                    }
                )
            },
            onSaveClick = { promo ->
                viewModel.savePromoCode(promo.code)
            }
        )
        categoryAdapter = CategoryAdapter { category ->
            (activity as? CustomerMainActivity)?.openServicesTab(category.id)
        }
        serviceAdapter = ServiceAdapter { service ->
            startActivity(Intent(requireContext(), ServiceDetailActivity::class.java).apply {
                putExtra(Constants.EXTRA_SERVICE_ID, service.id)
            })
        }

        binding.rvPromotions.layoutManager =
            LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false)
        binding.rvPromotions.adapter = promotionAdapter

        binding.rvCategories.layoutManager =
            LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false)
        binding.rvCategories.adapter = categoryAdapter

        binding.rvFeaturedServices.layoutManager = LinearLayoutManager(requireContext())
        binding.rvFeaturedServices.adapter = serviceAdapter

        binding.btnSearchShortcut.setOnClickListener {
            (activity as? CustomerMainActivity)?.openServicesTab(null)
        }
        binding.tvSeeAllServices.setOnClickListener {
            (activity as? CustomerMainActivity)?.openServicesTab(null)
        }
        binding.tvOpenVouchers.setOnClickListener {
            startActivity(Intent(requireContext(), VouchersActivity::class.java))
        }

        ImageLoader.load(
            imageView = binding.ivHeroBanner,
            url = ImageDefaults.URL_HERO_CUSTOMER,
            fallbackRes = R.drawable.img_hero_customer,
            maxSizePx = 1080
        )

        observeData()
        viewModel.loadCurrentUser()
        viewModel.loadCategories()
        viewModel.loadServices()
    }

    override fun onResume() {
        super.onResume()
        viewModel.loadVoucherOverview()
    }

    private fun observeData() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.userState.collect { state ->
                        if (state is UiState.Success) {
                            val name = state.data.fullName.ifBlank { "bạn" }
                            binding.tvGreeting.text = "Xin chào, $name!"
                        }
                    }
                }
                launch {
                    viewModel.voucherOverviewState.collect { state ->
                        if (state is UiState.Success && state.data.availablePromotions.isNotEmpty()) {
                            binding.sectionPromotions.visibility = View.VISIBLE
                            promotionAdapter.submitList(
                                list = state.data.availablePromotions,
                                savedPromoCodes = state.data.savedPromoCodes
                            )
                        } else if (state !is UiState.Loading) {
                            binding.sectionPromotions.visibility = View.GONE
                        }
                    }
                }
                launch {
                    viewModel.promoActionState.collect { state ->
                        when (state) {
                            is UiState.Success -> {
                                Toast.makeText(requireContext(), state.data, Toast.LENGTH_SHORT).show()
                                viewModel.resetPromoActionState()
                            }
                            is UiState.Error -> {
                                Toast.makeText(requireContext(), state.message, Toast.LENGTH_LONG).show()
                                viewModel.resetPromoActionState()
                            }
                            else -> Unit
                        }
                    }
                }
                launch {
                    viewModel.categoriesState.collect { state ->
                        when (state) {
                            is UiState.Loading -> {
                                binding.progressCategories.visibility = View.VISIBLE
                                binding.cardEmptyCategories.visibility = View.GONE
                            }
                            is UiState.Success -> {
                                binding.progressCategories.visibility = View.GONE
                                binding.cardEmptyCategories.visibility = View.GONE
                                categoryAdapter.submitList(state.data)
                            }
                            is UiState.Empty -> {
                                binding.progressCategories.visibility = View.GONE
                                binding.cardEmptyCategories.visibility = View.VISIBLE
                                categoryAdapter.submitList(emptyList())
                            }
                            is UiState.Error -> {
                                binding.progressCategories.visibility = View.GONE
                                binding.tvEmptyCategories.text = state.message
                                binding.cardEmptyCategories.visibility = View.VISIBLE
                            }
                            else -> Unit
                        }
                    }
                }
                launch {
                    viewModel.servicesState.collect { state ->
                        when (state) {
                            is UiState.Loading -> {
                                binding.progressServices.visibility = View.VISIBLE
                                binding.cardEmptyServices.visibility = View.GONE
                            }
                            is UiState.Success -> {
                                binding.progressServices.visibility = View.GONE
                                binding.cardEmptyServices.visibility = View.GONE
                                val featured = state.data.filter { it.isFeatured }
                                val displayList = if (featured.isNotEmpty()) featured else state.data.take(6)
                                serviceAdapter.submitList(displayList)
                            }
                            is UiState.Empty -> {
                                binding.progressServices.visibility = View.GONE
                                binding.cardEmptyServices.visibility = View.VISIBLE
                                serviceAdapter.submitList(emptyList())
                            }
                            is UiState.Error -> {
                                binding.progressServices.visibility = View.GONE
                                binding.tvEmptyServices.text = state.message
                                binding.cardEmptyServices.visibility = View.VISIBLE
                            }
                            else -> Unit
                        }
                    }
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
