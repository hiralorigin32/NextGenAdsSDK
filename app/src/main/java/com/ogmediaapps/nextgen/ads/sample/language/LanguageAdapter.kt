package com.ogmediaapps.nextgen.ads.sample.language

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.ogmediaapps.nextgen.ads.sample.databinding.ItemLanguageBinding
import com.ogmediaapps.nextgen.ads.sample.R

class LanguageAdapter(private val languages: List<AppLanguage>, selectedCode: String, private val onSelected: (AppLanguage) -> Unit ) : RecyclerView.Adapter<LanguageAdapter.ViewHolder>() {
    private var mselectedCode = selectedCode

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        ViewHolder(ItemLanguageBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun getItemCount() = languages.size

    override fun onBindViewHolder(holder: ViewHolder, position: Int) = holder.bind(languages[position])

    inner class ViewHolder(private val binding: ItemLanguageBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(language: AppLanguage) {
            val context = binding.root.context
            val isSelected = language.code == mselectedCode
            binding.tvFlag.text = language.flag
            binding.tvName.text = language.nativeName
            binding.tvCode.text = context.getString(R.string.nextgen_language_code_format, language.code.uppercase())
            binding.root.isSelected = isSelected
            binding.root.setBackgroundResource(
                if (isSelected) R.drawable.lan_item_selected_bg else R.drawable.lan_item_bg
            )
            binding.root.setOnClickListener {
                val position = bindingAdapterPosition
                if (position == RecyclerView.NO_POSITION || language.code == mselectedCode) return@setOnClickListener
                val previous = languages.indexOfFirst { it.code == mselectedCode }
                mselectedCode = language.code
                if (previous >= 0) notifyItemChanged(previous)
                notifyItemChanged(position)
                onSelected(language)
            }
        }
    }
}
