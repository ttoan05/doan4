package com.example.homeservice.ui.common

import com.example.homeservice.utils.EdgeToEdgeUtils
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.homeservice.data.model.Conversation
import com.example.homeservice.databinding.ActivityConversationsBinding
import com.example.homeservice.databinding.ItemConversationBinding
import com.example.homeservice.utils.Constants
import com.example.homeservice.utils.FormatUtils
import com.example.homeservice.utils.UiState
import com.example.homeservice.viewmodel.ChatViewModel
import kotlinx.coroutines.launch

class ConversationsActivity : AppCompatActivity() {

    private lateinit var binding: ActivityConversationsBinding
    private val viewModel: ChatViewModel by viewModels()
    private lateinit var adapter: ConversationAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityConversationsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        EdgeToEdgeUtils.applyToolbarAndBottomInsets(binding.root, binding.toolbar)

        binding.toolbar.setNavigationOnClickListener { finish() }

        adapter = ConversationAdapter { conv ->
            startActivity(Intent(this, ChatActivity::class.java).apply {
                putExtra(Constants.EXTRA_CONVERSATION_ID, conv.id)
                putExtra(Constants.EXTRA_CHAT_TITLE, "Đơn #${conv.bookingId.take(6).uppercase()}")
            })
        }
        binding.rvConversations.layoutManager = LinearLayoutManager(this)
        binding.rvConversations.adapter = adapter

        observeData()
    }

    override fun onResume() {
        super.onResume()
        viewModel.loadConversations()
    }

    private fun observeData() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.conversationsState.collect { state ->
                    when (state) {
                        is UiState.Loading -> {
                            binding.progressBar.visibility = View.VISIBLE
                            binding.layoutEmpty.visibility = View.GONE
                        }
                        is UiState.Success -> {
                            binding.progressBar.visibility = View.GONE
                            binding.layoutEmpty.visibility = View.GONE
                            adapter.submitList(state.data)
                        }
                        is UiState.Empty -> {
                            binding.progressBar.visibility = View.GONE
                            binding.layoutEmpty.visibility = View.VISIBLE
                            adapter.submitList(emptyList())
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

    private class ConversationAdapter(
        private val onClick: (Conversation) -> Unit
    ) : RecyclerView.Adapter<ConversationAdapter.VH>() {

        private val items = mutableListOf<Conversation>()

        fun submitList(list: List<Conversation>) {
            items.clear()
            items.addAll(list)
            notifyDataSetChanged()
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val binding = ItemConversationBinding.inflate(LayoutInflater.from(parent.context), parent, false)
            return VH(binding)
        }

        override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(items[position])
        override fun getItemCount(): Int = items.size

        inner class VH(private val binding: ItemConversationBinding) : RecyclerView.ViewHolder(binding.root) {
            fun bind(item: Conversation) {
                binding.tvConversationTitle.text = "Hội thoại đơn #${item.bookingId.take(6).uppercase()}"
                binding.tvLastMessage.text = item.lastMessage.ifBlank { "Chưa có tin nhắn" }
                binding.tvTime.text = FormatUtils.formatTimestamp(item.lastMessageAt)
                binding.root.setOnClickListener { onClick(item) }
            }
        }
    }
}
