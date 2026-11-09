package com.alexender.fileconverter.fragments

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.fragment.app.Fragment
import com.alexender.fileconverter.ImageToPdfActivity
import com.alexender.fileconverter.PdfToImagesActivity
import com.alexender.fileconverter.R
import com.google.android.material.card.MaterialCardView

class ConversionsFragment:
        Fragment(R.layout.fragment_conversions){
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val imageToPDFCard = view.findViewById<MaterialCardView>(R.id.imageToPdfCard)
        val pdfToImagesCard = view.findViewById<MaterialCardView>(R.id.pdfToImagesCard)

        imageToPDFCard.setOnClickListener {
            startActivity(Intent(requireContext(), ImageToPdfActivity::class.java))
        }

        pdfToImagesCard.setOnClickListener {
            startActivity(Intent(requireContext(), PdfToImagesActivity::class.java))
        }
    }
}