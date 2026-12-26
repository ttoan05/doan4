package com.example.homeservice.ui.common

import com.example.homeservice.utils.EdgeToEdgeUtils
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.homeservice.R
import com.example.homeservice.data.model.Message
import com.example.homeservice.databinding.ActivityChatBinding
import com.example.homeservice.utils.Constants
import com.example.homeservice.utils.FormatUtils
import com.example.homeservice.utils.UiState
import com.example.homeservice.viewmodel.ChatViewModel
import kotlinx.coroutines.launch

class ChatActivity : AppCompatActivity() {

    private lateinit var binding: ActivityChatBinding
    private val viewModel: ChatViewModel by viewModels()
    private lateinit var adapter: MessageAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityChatBinding.inflate(layoutInflater)
        setContentView(binding.root)
        EdgeToEdgeUtils.applyToolbarAndBottomInsets(binding.root, binding.toolbar, includeIme = true)

        binding.toolbar.title = intent.getStringExtra(Constants.EXTRA_CHAT_TITLE) ?: "Trao đổi"
        binding.toolbar.setNavigationOnClickListener { finish() }

        val conversationId = intent.getStringExtra(Constants.EXTRA_CONVERSATION_ID).orEmpty()
        if (conversationId.isBlank()) {
            finish()
            return
        }

        adapter = MessageAdapter(viewModel.currentUid().orEmpty())
        val layoutManager = LinearLayoutManager(this).apply { stackFromEnd = true }
        binding.rvMessages.layoutManager = layoutManager
        binding.rvMessages.adapter = adapter

        binding.btnSend.setOnClickListener {
            val text = binding.etMessage.text?.toString().orEmpty().trim()
            if (text.isEmpty()) return@setOnClickListener
            binding.etMessage.setText("")
            viewModel.sendMessage(conversationId, text)
        }

        observeData()
        viewModel.observeMessages(conversationId)
    }

    private fun observeData() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.messagesState.collect { state ->
                        when (state) {
                            is UiState.Loading -> binding.progressBar.visibility = View.VISIBLE
                            is UiState.Success -> {
                                binding.progressBar.visibility = View.GONE
                                binding.tvEmpty.visibility = View.GONE
                                adapter.submitList(state.data)
                                if (state.data.isNotEmpty()) {
                                    binding.rvMessages.scrollToPosition(state.data.lastIndex)
                                }
                            }
                            is UiState.Empty -> {
                                binding.progressBar.visibility = View.GONE
                                binding.tvEmpty.visibility = View.VISIBLE
                                adapter.submitList(emptyList())
                            }
                            is UiState.Error -> {
                                binding.progressBar.visibility = View.GONE
                                binding.tvEmpty.text = state.message
                                binding.tvEmpty.visibility = View.VISIBLE
                            }
                            else -> Unit
                        }
                    }
                }
                launch {
                    viewModel.sendState.collect { state ->
                        if (state is UiState.Error) {
                            Toast.makeText(this@ChatActivity, state.message, Toast.LENGTH_SHORT).show()
                            viewModel.resetSendState()
                        }
                    }
                }
            }
        }
    }

    private class MessageAdapter(
        private val currentUid: String
    ) : RecyclerView.Adapter<MessageAdapter.VH>() {

        private val items = mutableListOf<Message>()

        fun submitList(list: List<Message>) {
            items.clear()
            items.addAll(list)
            notifyDataSetChanged()
        }

        override fun getItemViewType(position: Int): Int {
            return if (items[position].senderId == currentUid) VIEW_SENT else VIEW_RECEIVED
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val layoutId = if (viewType == VIEW_SENT) {
                R.layout.item_message_sent
            } else {
                R.layout.item_message_received
            }
            val view = LayoutInflater.from(parent.context).inflate(layoutId, parent, false)
            return VH(view)
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            val msg = items[position]
            holder.tvMessage.text = msg.text
            holder.tvTime.text = FormatUtils.formatTimestamp(msg.createdAt)
        }

        override fun getItemCount(): Int = items.size

        class VH(view: View) : RecyclerView.ViewHolder(view) {
            val tvMessage: TextView = view.findViewById(R.id.tvMessage)
            val tvTime: TextView = view.findViewById(R.id.tvTime)
        }

        companion object {
            private const val VIEW_SENT = 1
            private const val VIEW_RECEIVED = 2
        }
    }
}
