package com.example.homeservice.ui.admin

import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.homeservice.data.model.Category
import com.example.homeservice.data.model.ServiceItem
import com.example.homeservice.data.remote.CloudinaryUploadSource
import com.example.homeservice.databinding.ActivityAdminCatalogBinding
import com.example.homeservice.databinding.DialogAdminCategoryBinding
import com.example.homeservice.databinding.DialogAdminServiceBinding
import com.example.homeservice.utils.Constants
import com.example.homeservice.utils.EdgeToEdgeUtils
import com.example.homeservice.utils.ImageDefaults
import com.example.homeservice.utils.ImageLoader
import com.example.homeservice.utils.UiState
import com.example.homeservice.viewmodel.AdminViewModel
import com.google.android.material.tabs.TabLayout
import kotlinx.coroutines.launch

class AdminCatalogActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAdminCatalogBinding
    private val viewModel: AdminViewModel by viewModels()
    private val cloudinaryUploader = CloudinaryUploadSource()

    private lateinit var categoryAdapter: AdminCategoryAdapter
    private lateinit var serviceAdapter: AdminServiceAdapter
    private var categoriesCache: List<Category> = emptyList()
    private var isCategoryTab = true
    private var selectedCategoryFilterId: String? = null
    private var suppressFilterCallback = false

    private var onImagePickedCallback: ((Uri) -> Unit)? = null
    private val pickImageLauncher = registerForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onImagePickedCallback?.invoke(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAdminCatalogBinding.inflate(layoutInflater)
        setContentView(binding.root)
        EdgeToEdgeUtils.applyToolbarAndBottomInsets(binding.root, binding.toolbar)

        binding.toolbar.setNavigationOnClickListener { finish() }

        categoryAdapter = AdminCategoryAdapter(
            onToggle = { cat, active -> viewModel.toggleCategoryActive(cat, active) },
            onEdit = { cat -> showCategoryDialog(cat) },
            onDelete = { cat -> confirmDeleteCategory(cat) }
        )
        serviceAdapter = AdminServiceAdapter(
            onToggle = { svc, active -> viewModel.toggleServiceActive(svc, active, selectedCategoryFilterId) },
            onEdit = { svc -> showServiceDialog(svc) },
            onDelete = { svc -> confirmDeleteService(svc) }
        )

        binding.rvItems.layoutManager = LinearLayoutManager(this)
        binding.rvItems.adapter = categoryAdapter

        binding.spCategoryFilter.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (suppressFilterCallback || isCategoryTab) return
                selectedCategoryFilterId = if (position == 0) null else categoriesCache.getOrNull(position - 1)?.id
                viewModel.loadServices(selectedCategoryFilterId)
            }
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }

        binding.tabLayout.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab) {
                isCategoryTab = tab.position == 0
                binding.layoutCategoryFilter.visibility = if (isCategoryTab) View.GONE else View.VISIBLE
                binding.rvItems.adapter = if (isCategoryTab) categoryAdapter else serviceAdapter
                if (isCategoryTab) {
                    viewModel.loadCategories()
                } else {
                    viewModel.loadCategories()
                    viewModel.loadServices(selectedCategoryFilterId)
                }
            }
            override fun onTabUnselected(tab: TabLayout.Tab) = Unit
            override fun onTabReselected(tab: TabLayout.Tab) = Unit
        })

        binding.fabAdd.setOnClickListener {
            if (isCategoryTab) showCategoryDialog(null) else showServiceDialog(null)
        }

        binding.btnSeedSample.setOnClickListener {
            confirmSeedSampleCatalog()
        }

        observeData()
        viewModel.loadCategories()
    }

    private fun observeData() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.categoriesState.collect { state ->
                        if (state is UiState.Success) {
                            categoriesCache = state.data
                            categoryAdapter.submitList(state.data)
                            updateCategoryFilterSpinner()
                        } else if (state is UiState.Empty) {
                            categoriesCache = emptyList()
                            categoryAdapter.submitList(emptyList())
                            updateCategoryFilterSpinner()
                        }
                        if (isCategoryTab) renderState(state)
                    }
                }
                launch {
                    viewModel.servicesState.collect { state ->
                        if (state is UiState.Success) {
                            serviceAdapter.submitList(state.data)
                        } else if (state is UiState.Empty) {
                            serviceAdapter.submitList(emptyList())
                        }
                        if (!isCategoryTab) renderState(state)
                    }
                }
                launch {
                    viewModel.actionMessage.collect { event ->
                        event?.let { (_, msg) ->
                            Toast.makeText(this@AdminCatalogActivity, msg, Toast.LENGTH_SHORT).show()
                            viewModel.clearActionMessage()
                        }
                    }
                }
            }
        }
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
                binding.tvEmpty.text = "Chưa có dữ liệu. Bấm nút + để thêm mới."
            }
            is UiState.Error -> {
                binding.progressBar.visibility = View.GONE
                binding.tvEmpty.visibility = View.VISIBLE
                binding.tvEmpty.text = state.message
            }
            else -> Unit
        }
    }

    private fun showCategoryDialog(existing: Category?) {
        val db = DialogAdminCategoryBinding.inflate(layoutInflater)
        var currentIconUrl = existing?.iconUrl.orEmpty()
        var isUploading = false

        fun refreshPreview() {
            val previewName = db.etName.text?.toString().orEmpty().ifBlank { existing?.name.orEmpty() }
            if (currentIconUrl.isNotBlank()) {
                ImageLoader.load(
                    db.ivPreview,
                    currentIconUrl,
                    ImageDefaults.categoryDrawable(previewName),
                    240
                )
                db.btnClearImage.visibility = View.VISIBLE
                db.tvImageStatus.text = "Đã gắn ảnh Cloudinary."
            } else {
                db.ivPreview.setImageResource(ImageDefaults.categoryDrawable(previewName))
                db.btnClearImage.visibility = View.GONE
                db.tvImageStatus.text = "Dùng ảnh mặc định theo tên nếu bỏ trống."
            }
        }

        if (existing != null) {
            db.etName.setText(existing.name)
            db.etDescription.setText(existing.description)
            db.etOrder.setText(existing.order.toString())
            db.switchActive.isChecked = existing.isActive
        }
        refreshPreview()

        val dialog = AlertDialog.Builder(this)
            .setTitle(if (existing == null) "Thêm danh mục" else "Sửa danh mục")
            .setView(db.root)
            .setNegativeButton("Hủy", null)
            .setPositiveButton("Lưu", null)
            .create()

        db.btnClearImage.setOnClickListener {
            currentIconUrl = ""
            refreshPreview()
        }

        db.btnPickImage.setOnClickListener {
            onImagePickedCallback = { uri ->
                isUploading = true
                db.progressUpload.visibility = View.VISIBLE
                db.btnPickImage.isEnabled = false
                db.tvImageStatus.text = "Đang tải ảnh lên Cloudinary..."
                dialog.getButton(AlertDialog.BUTTON_POSITIVE)?.isEnabled = false
                lifecycleScope.launch {
                    runCatching {
                        cloudinaryUploader.uploadImage(
                            context = applicationContext,
                            imageUri = uri,
                            folder = Constants.CLOUDINARY_FOLDER_CATEGORIES,
                            maxDimensionPx = 960
                        )
                    }.onSuccess { secureUrl ->
                        currentIconUrl = secureUrl
                        refreshPreview()
                    }.onFailure { err ->
                        db.tvImageStatus.text = "Tải ảnh lỗi: ${err.message}"
                        Toast.makeText(this@AdminCatalogActivity, err.message, Toast.LENGTH_LONG).show()
                    }
                    isUploading = false
                    db.progressUpload.visibility = View.GONE
                    db.btnPickImage.isEnabled = true
                    dialog.getButton(AlertDialog.BUTTON_POSITIVE)?.isEnabled = true
                }
            }
            pickImageLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        }

        dialog.setOnDismissListener { onImagePickedCallback = null }
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                if (isUploading) return@setOnClickListener
                val name = db.etName.text?.toString()?.trim().orEmpty()
                if (name.isEmpty()) {
                    Toast.makeText(this, "Tên danh mục không được để trống.", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                val order = db.etOrder.text?.toString()?.toIntOrNull() ?: 0
                val finalIconUrl = currentIconUrl.ifBlank { ImageDefaults.categoryUrl(name) }
                val model = (existing ?: Category()).copy(
                    name = name,
                    description = db.etDescription.text?.toString().orEmpty(),
                    iconUrl = finalIconUrl,
                    order = order,
                    isActive = db.switchActive.isChecked
                )
                viewModel.saveCategory(model)
                dialog.dismiss()
            }
        }
        dialog.show()
    }

    private fun updateCategoryFilterSpinner() {
        val labels = listOf("Tất cả danh mục") + categoriesCache.map { it.name }
        val prevIndex = if (selectedCategoryFilterId == null) {
            0
        } else {
            val found = categoriesCache.indexOfFirst { it.id == selectedCategoryFilterId }
            if (found >= 0) found + 1 else {
                selectedCategoryFilterId = null
                0
            }
        }
        suppressFilterCallback = true
        binding.spCategoryFilter.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, labels)
        binding.spCategoryFilter.setSelection(prevIndex, false)
        suppressFilterCallback = false
    }

    private fun confirmDeleteCategory(category: Category) {
        lifecycleScope.launch {
            val countResult = viewModel.countServicesInCategory(category.id)
            countResult
                .onSuccess { count ->
                    if (count > 0) {
                        AlertDialog.Builder(this@AdminCatalogActivity)
                            .setTitle("Không thể xóa danh mục")
                            .setMessage("Danh mục \"${category.name}\" đang có $count dịch vụ. Vui lòng xóa hoặc chuyển các dịch vụ đó sang danh mục khác trước.")
                            .setPositiveButton("Đã hiểu", null)
                            .show()
                    } else {
                        AlertDialog.Builder(this@AdminCatalogActivity)
                            .setTitle("Xóa danh mục?")
                            .setMessage("Bạn có chắc muốn xóa \"${category.name}\"?")
                            .setNegativeButton("Hủy", null)
                            .setPositiveButton("Xóa") { _, _ -> viewModel.deleteCategory(category) }
                            .show()
                    }
                }
                .onFailure {
                    Toast.makeText(this@AdminCatalogActivity, it.message ?: "Không thể kiểm tra danh mục.", Toast.LENGTH_LONG).show()
                }
        }
    }

    private fun showServiceDialog(existing: ServiceItem?) {
        if (categoriesCache.isEmpty()) {
            Toast.makeText(this, "Hãy tạo ít nhất 1 danh mục trước khi thêm dịch vụ.", Toast.LENGTH_LONG).show()
            return
        }
        val db = DialogAdminServiceBinding.inflate(layoutInflater)
        val catNames = categoriesCache.map { it.name }
        db.spCategory.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, catNames)

        var currentImageUrl = existing?.imageUrl.orEmpty()
        var isUploading = false

        fun refreshPreview() {
            val previewName = db.etName.text?.toString().orEmpty().ifBlank { existing?.name.orEmpty() }
            val previewCat = categoriesCache.getOrNull(db.spCategory.selectedItemPosition)?.name.orEmpty()
            if (currentImageUrl.isNotBlank()) {
                ImageLoader.load(
                    db.ivPreview,
                    currentImageUrl,
                    ImageDefaults.serviceDrawable(previewName, previewCat),
                    260
                )
                db.btnClearImage.visibility = View.VISIBLE
                db.tvImageStatus.text = "Đã gắn ảnh Cloudinary."
            } else {
                db.ivPreview.setImageResource(ImageDefaults.serviceDrawable(previewName, previewCat))
                db.btnClearImage.visibility = View.GONE
                db.tvImageStatus.text = "Dùng ảnh mặc định theo dịch vụ nếu bỏ trống."
            }
        }

        if (existing != null) {
            val idx = categoriesCache.indexOfFirst { it.id == existing.categoryId }.coerceAtLeast(0)
            db.spCategory.setSelection(idx)
            db.etName.setText(existing.name)
            db.etBasePrice.setText(existing.basePrice.toLong().toString())
            db.etDescription.setText(existing.description)
            db.switchFeatured.isChecked = existing.isFeatured
            db.switchActive.isChecked = existing.isActive
        }
        refreshPreview()

        val dialog = AlertDialog.Builder(this)
            .setTitle(if (existing == null) "Thêm dịch vụ" else "Sửa dịch vụ")
            .setView(db.root)
            .setNegativeButton("Hủy", null)
            .setPositiveButton("Lưu", null)
            .create()

        db.btnClearImage.setOnClickListener {
            currentImageUrl = ""
            refreshPreview()
        }

        db.btnPickImage.setOnClickListener {
            onImagePickedCallback = { uri ->
                isUploading = true
                db.progressUpload.visibility = View.VISIBLE
                db.btnPickImage.isEnabled = false
                db.tvImageStatus.text = "Đang tải ảnh lên Cloudinary..."
                dialog.getButton(AlertDialog.BUTTON_POSITIVE)?.isEnabled = false
                lifecycleScope.launch {
                    runCatching {
                        cloudinaryUploader.uploadImage(
                            context = applicationContext,
                            imageUri = uri,
                            folder = Constants.CLOUDINARY_FOLDER_SERVICES,
                            maxDimensionPx = 1080
                        )
                    }.onSuccess { secureUrl ->
                        currentImageUrl = secureUrl
                        refreshPreview()
                    }.onFailure { err ->
                        db.tvImageStatus.text = "Tải ảnh lỗi: ${err.message}"
                        Toast.makeText(this@AdminCatalogActivity, err.message, Toast.LENGTH_LONG).show()
                    }
                    isUploading = false
                    db.progressUpload.visibility = View.GONE
                    db.btnPickImage.isEnabled = true
                    dialog.getButton(AlertDialog.BUTTON_POSITIVE)?.isEnabled = true
                }
            }
            pickImageLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        }

        dialog.setOnDismissListener { onImagePickedCallback = null }
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                if (isUploading) return@setOnClickListener
                val name = db.etName.text?.toString()?.trim().orEmpty()
                val price = db.etBasePrice.text?.toString()?.toDoubleOrNull()
                if (name.isEmpty() || price == null || price < 0) {
                    Toast.makeText(this, "Vui lòng nhập tên dịch vụ và giá hợp lệ.", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                val selectedCat = categoriesCache[db.spCategory.selectedItemPosition]
                val finalImageUrl = currentImageUrl.ifBlank {
                    ImageDefaults.serviceUrl(name, selectedCat.name)
                }
                val model = (existing ?: ServiceItem()).copy(
                    categoryId = selectedCat.id,
                    categoryName = selectedCat.name,
                    name = name,
                    basePrice = price,
                    imageUrl = finalImageUrl,
                    description = db.etDescription.text?.toString().orEmpty(),
                    isFeatured = db.switchFeatured.isChecked,
                    isActive = db.switchActive.isChecked
                )
                viewModel.saveService(model, selectedCategoryFilterId)
                dialog.dismiss()
            }
        }
        dialog.show()
    }

    private fun confirmSeedSampleCatalog() {
        val summary = """
            Thao tác này sẽ ghi dữ liệu thật kèm ảnh Cloudinary vào Firestore:

            • 8 danh mục: Điện lạnh, Vệ sinh nhà cửa, Giặt nệm & Sofa, Vệ sinh bếp, Điện dân dụng, Ống nước, Gia dụng, Sửa chữa nhà
            • 20 dịch vụ phổ biến kèm giá tham khảo & ảnh chụp thực tế

            (Các mục đã có sẵn sẽ được giữ nguyên và tự động bổ sung ảnh Cloudinary nếu đang trống.)
        """.trimIndent()
        AlertDialog.Builder(this)
            .setTitle("Thêm / đồng bộ dữ liệu & ảnh?")
            .setMessage(summary)
            .setNegativeButton("Hủy", null)
            .setPositiveButton("Thực hiện") { _, _ ->
                viewModel.seedSampleCatalog(selectedCategoryFilterId)
            }
            .show()
    }

    private fun confirmDeleteService(service: ServiceItem) {
        AlertDialog.Builder(this)
            .setTitle("Xóa dịch vụ?")
            .setMessage("Bạn có chắc muốn xóa \"${service.name}\"?")
            .setNegativeButton("Hủy", null)
            .setPositiveButton("Xóa") { _, _ -> viewModel.deleteService(service, selectedCategoryFilterId) }
            .show()
    }
}
