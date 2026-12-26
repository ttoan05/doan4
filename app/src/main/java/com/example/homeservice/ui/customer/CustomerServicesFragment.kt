package com.example.homeservice.ui.customer

import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.core.content.ContextCompat
import com.example.homeservice.R
import com.example.homeservice.data.model.Category
import com.example.homeservice.data.model.ServiceItem
import com.example.homeservice.databinding.FragmentCustomerServicesBinding
import com.example.homeservice.utils.Constants
import com.example.homeservice.utils.UiState
import com.example.homeservice.viewmodel.CustomerViewModel
import com.google.android.material.chip.Chip
import kotlinx.coroutines.launch

class CustomerServicesFragment : Fragment() {

    private var _binding: FragmentCustomerServicesBinding? = null
    private val binding get() = _binding!!
    private val viewModel: CustomerViewModel by viewModels()

    private lateinit var serviceAdapter: ServiceAdapter
    private var allServices: List<ServiceItem> = emptyList()
    private var selectedCategoryId: String? = null
    private var featuredOnly: Boolean = false
    private var sortMode: Int = 0 // 0=name, 1=price asc, 2=price desc

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        selectedCategoryId = arguments?.getString(ARG_CATEGORY_ID)
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentCustomerServicesBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        serviceAdapter = ServiceAdapter { service ->
            startActivity(Intent(requireContext(), ServiceDetailActivity::class.java).apply {
                putExtra(Constants.EXTRA_SERVICE_ID, service.id)
            })
        }
        binding.rvServices.layoutManager = LinearLayoutManager(requireContext())
        binding.rvServices.adapter = serviceAdapter

        binding.etSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = applyFilters()
            override fun afterTextChanged(s: Editable?) = Unit
        })

        binding.btnSort.setOnClickListener {
            sortMode = (sortMode + 1) % 3
            binding.btnSort.text = when (sortMode) {
                1 -> "Sắp xếp: Giá tăng"
                2 -> "Sắp xếp: Giá giảm"
                else -> "Sắp xếp: Tên"
            }
            applyFilters()
        }

        observeData()
        viewModel.loadCategories()
        viewModel.loadServices()
    }

    private fun observeData() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.categoriesState.collect { state ->
                        if (state is UiState.Success) {
                            renderCategoryChips(state.data)
                        }
                    }
                }
                launch {
                    viewModel.servicesState.collect { state ->
                        when (state) {
                            is UiState.Loading -> {
                                binding.progressBar.visibility = View.VISIBLE
                                binding.layoutEmpty.visibility = View.GONE
                            }
                            is UiState.Success -> {
                                binding.progressBar.visibility = View.GONE
                                allServices = state.data
                                applyFilters()
                            }
                            is UiState.Empty -> {
                                binding.progressBar.visibility = View.GONE
                                allServices = emptyList()
                                applyFilters()
                            }
                            is UiState.Error -> {
                                binding.progressBar.visibility = View.GONE
                                binding.tvEmpty.text = state.message
                                binding.layoutEmpty.visibility = View.VISIBLE
                            }
                            else -> Unit
                        }
                    }
                }
            }
        }
    }

    private fun renderCategoryChips(categories: List<Category>) {
        binding.chipGroupCategories.removeAllViews()

        fun createFilterChip(label: String, checked: Boolean, onTap: () -> Unit): Chip {
            val ctx = requireContext()
            return Chip(ctx).apply {
                text = label
                isCheckable = true
                isChecked = checked
                isCheckedIconVisible = false
                chipBackgroundColor = ContextCompat.getColorStateList(ctx, R.color.chip_bg_selector)
                setTextColor(ContextCompat.getColorStateList(ctx, R.color.chip_text_selector))
                chipStrokeColor = ContextCompat.getColorStateList(ctx, R.color.chip_stroke_selector)
                chipStrokeWidth = resources.displayMetrics.density
                shapeAppearanceModel = shapeAppearanceModel.toBuilder()
                    .setAllCornerSizes(999f * resources.displayMetrics.density)
                    .build()
                setEnsureMinTouchTargetSize(true)
                setOnClickListener { onTap() }
            }
        }

        binding.chipGroupCategories.addView(
            createFilterChip("Tất cả", selectedCategoryId == null && !featuredOnly) {
                selectedCategoryId = null
                featuredOnly = false
                applyFilters()
            }
        )

        binding.chipGroupCategories.addView(
            createFilterChip("Nổi bật", featuredOnly) {
                selectedCategoryId = null
                featuredOnly = true
                applyFilters()
            }
        )

        categories.forEach { cat ->
            binding.chipGroupCategories.addView(
                createFilterChip(cat.name, selectedCategoryId == cat.id) {
                    selectedCategoryId = cat.id
                    featuredOnly = false
                    applyFilters()
                }
            )
        }
    }

    private fun applyFilters() {
        val keyword = binding.etSearch.text?.toString()?.trim()?.lowercase().orEmpty()
        var filtered = allServices.filter { item ->
            val matchCat = if (featuredOnly) item.isFeatured else (selectedCategoryId == null || item.categoryId == selectedCategoryId)
            val matchKeyword = keyword.isEmpty() ||
                item.name.lowercase().contains(keyword) ||
                item.description.lowercase().contains(keyword) ||
                item.categoryName.lowercase().contains(keyword)
            matchCat && matchKeyword
        }

        filtered = when (sortMode) {
            1 -> filtered.sortedBy { it.basePrice }
            2 -> filtered.sortedByDescending { it.basePrice }
            else -> filtered.sortedBy { it.name.lowercase() }
        }

        serviceAdapter.submitList(filtered)
        binding.tvCount.text = "${filtered.size} dịch vụ"
        binding.layoutEmpty.visibility = if (filtered.isEmpty()) View.VISIBLE else View.GONE
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        private const val ARG_CATEGORY_ID = "arg_category_id"

        fun newInstance(categoryId: String?): CustomerServicesFragment {
            return CustomerServicesFragment().apply {
                arguments = Bundle().apply {
                    putString(ARG_CATEGORY_ID, categoryId)
                }
            }
        }
    }
}
