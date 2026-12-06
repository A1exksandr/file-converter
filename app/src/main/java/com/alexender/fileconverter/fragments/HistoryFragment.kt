
package com.alexender.fileconverter.fragments

import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.alexender.fileconverter.R
import com.alexender.fileconverter.adapters.ConversionHistoryAdapter
import com.alexender.fileconverter.data.ConversionDatabaseHelper
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class HistoryFragment : Fragment(R.layout.fragment_history) {

    private lateinit var historyRecyclerView: RecyclerView
    private lateinit var emptyHistoryText: TextView
    private lateinit var clearHistoryButton: MaterialButton

    private val historyAdapter = ConversionHistoryAdapter()

    private val database by lazy {
        ConversionDatabaseHelper.getInstance(
            requireContext().applicationContext
        )
    }

    override fun onViewCreated(
        view: View,
        savedInstanceState: Bundle?
    ) {
        super.onViewCreated(view, savedInstanceState)

        historyRecyclerView =
            view.findViewById(R.id.historyRecyclerView)

        emptyHistoryText =
            view.findViewById(R.id.emptyHistoryText)

        clearHistoryButton =
            view.findViewById(R.id.clearHistoryButton)

        historyRecyclerView.layoutManager =
            LinearLayoutManager(requireContext())

        historyRecyclerView.adapter = historyAdapter

        clearHistoryButton.setOnClickListener {
            showClearHistoryDialog()
        }
    }

    override fun onResume() {
        super.onResume()

        // Загружаем свежие записи при открытии вкладки.
        if (view != null) {
            loadHistory()
        }
    }

    private fun loadHistory() {

        viewLifecycleOwner.lifecycleScope.launch {

            try {
                val records = withContext(Dispatchers.IO) {
                    database.getAllConversions()
                }

                historyAdapter.submitList(records)

                val hasRecords = records.isNotEmpty()

                emptyHistoryText.visibility =
                    if (hasRecords) View.GONE else View.VISIBLE

                clearHistoryButton.visibility =
                    if (hasRecords) View.VISIBLE else View.GONE

            } catch (e: Exception) {
                emptyHistoryText.setText(R.string.history_load_error)
                emptyHistoryText.visibility = View.VISIBLE
                clearHistoryButton.visibility = View.GONE
            }
        }
    }

    private fun showClearHistoryDialog() {

        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.clear_history)
            .setMessage(R.string.clear_history_confirmation)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.clear_history) { _, _ ->
                clearHistory()
            }
            .show()
    }

    private fun clearHistory() {

        viewLifecycleOwner.lifecycleScope.launch {

            try {
                withContext(Dispatchers.IO) {
                    database.clearHistory()
                }

                loadHistory()

            } catch (e: Exception) {
                emptyHistoryText.setText(R.string.history_clear_error)
                emptyHistoryText.visibility = View.VISIBLE
            }
        }
    }

    override fun onDestroyView() {
        historyRecyclerView.adapter = null
        super.onDestroyView()
    }
}
