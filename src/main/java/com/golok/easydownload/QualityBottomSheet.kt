package com.golok.easydownload

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.golok.easydownload.databinding.QualityBottomSheetBinding

import com.google.android.material.bottomsheet.BottomSheetDialogFragment

class QualityBottomSheet : BottomSheetDialogFragment() {

    private var _binding: QualityBottomSheetBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = QualityBottomSheetBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupUI()
    }

    private fun setupUI() {
        // Display quality options
    }



    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}