/*
 * Copyright (c) 2002-2021, City of Paris
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions
 * are met:
 *
 *  1. Redistributions of source code must retain the above copyright notice
 *     and the following disclaimer.
 *
 *  2. Redistributions in binary form must reproduce the above copyright notice
 *     and the following disclaimer in the documentation and/or other materials
 *     provided with the distribution.
 *
 *  3. Neither the name of 'Mairie de Paris' nor 'Lutece' nor the names of its
 *     contributors may be used to endorse or promote products derived from
 *     this software without specific prior written permission.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS"
 * AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE
 * IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE
 * ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT HOLDERS OR CONTRIBUTORS BE
 * LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR
 * CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF
 * SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS
 * INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN
 * CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE)
 * ARISING IN ANY WAY OUT OF THE USE OF THIS SOFTWARE, EVEN IF ADVISED OF THE
 * POSSIBILITY OF SUCH DAMAGE.
 *
 * License 1.0
 */
package fr.paris.lutece.plugins.blog.web;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.StringWriter;
import java.net.URLConnection;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

import jakarta.enterprise.context.SessionScoped;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.sax.SAXTransformerFactory;
import javax.xml.transform.sax.TransformerHandler;
import javax.xml.transform.stream.StreamResult;

import fr.paris.lutece.plugins.blog.service.BlogParameterService;
import fr.paris.lutece.plugins.blog.utils.BlogUtils;
import fr.paris.lutece.util.ReferenceItem;
import org.apache.commons.collections.CollectionUtils;
import org.apache.commons.lang3.ArrayUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.math.NumberUtils;
import org.outerj.daisy.diff.HtmlCleaner;
import org.outerj.daisy.diff.html.HTMLDiffer;
import org.outerj.daisy.diff.html.HtmlSaxDiffOutput;
import org.outerj.daisy.diff.html.TextNodeComparator;
import org.outerj.daisy.diff.html.dom.DomTreeBuilder;
import org.xml.sax.InputSource;

import fr.paris.lutece.api.user.User;
import fr.paris.lutece.plugins.blog.business.Blog;
import fr.paris.lutece.plugins.blog.business.BlogHome;
import fr.paris.lutece.plugins.blog.business.BlogSearchFilter;
import fr.paris.lutece.plugins.blog.business.ContentType;
import fr.paris.lutece.plugins.blog.business.DocContent;
import fr.paris.lutece.plugins.blog.business.DocContentHome;
import fr.paris.lutece.plugins.blog.business.Tag;
import fr.paris.lutece.plugins.blog.business.TagHome;
import fr.paris.lutece.plugins.blog.business.portlet.BlogPublication;
import fr.paris.lutece.plugins.blog.business.portlet.BlogPublicationHome;
import fr.paris.lutece.plugins.blog.service.BlogService;
import fr.paris.lutece.plugins.blog.service.BlogServiceSession;
import fr.paris.lutece.plugins.blog.service.BlogSessionListner;
import fr.paris.lutece.plugins.blog.service.docsearch.BlogSearchService;
import fr.paris.lutece.plugins.blog.utils.BlogLock;
import fr.paris.lutece.portal.business.rbac.RBAC;
import fr.paris.lutece.portal.business.user.AdminUser;
import fr.paris.lutece.portal.service.admin.AccessDeniedException;
import fr.paris.lutece.portal.service.admin.AdminUserService;
import fr.paris.lutece.portal.service.datastore.DatastoreService;
import fr.paris.lutece.portal.service.editor.RichTextContentService;
import fr.paris.lutece.portal.service.i18n.I18nService;
import fr.paris.lutece.portal.service.message.AdminMessage;
import fr.paris.lutece.portal.service.message.AdminMessageService;
import fr.paris.lutece.portal.service.rbac.RBACService;
import fr.paris.lutece.portal.service.resource.ExtendableResourceRemovalListenerService;
import fr.paris.lutece.portal.service.template.HtmlMarkup;
import fr.paris.lutece.portal.service.upload.MultipartItem;
import fr.paris.lutece.portal.service.util.AppLogService;
import fr.paris.lutece.portal.web.LocalVariables;
import fr.paris.lutece.plugins.blog.service.BlogAjaxTokenService;
import jakarta.servlet.http.HttpServletResponse;
import fr.paris.lutece.portal.service.util.AppPathService;
import fr.paris.lutece.portal.service.util.AppPropertiesService;
import fr.paris.lutece.portal.util.mvc.admin.annotations.Controller;
import fr.paris.lutece.portal.util.mvc.commons.annotations.Action;
import fr.paris.lutece.portal.util.mvc.commons.annotations.View;
import fr.paris.lutece.portal.util.mvc.utils.MVCUtils;
import fr.paris.lutece.portal.web.resource.ExtendableResourcePluginActionManager;
import fr.paris.lutece.portal.web.upload.MultipartHttpServletRequest;
import fr.paris.lutece.portal.web.util.LocalizedPaginator;
import fr.paris.lutece.util.ReferenceList;
import fr.paris.lutece.util.html.AbstractPaginator;
import fr.paris.lutece.util.json.ErrorJsonResponse;
import fr.paris.lutece.util.json.JsonResponse;
import fr.paris.lutece.util.json.JsonUtil;
import fr.paris.lutece.util.sort.AttributeComparator;
import fr.paris.lutece.util.url.UrlItem;
/**
 * This class provides the user interface to manage Blog features ( manage, create, modify, remove )
 */
@SessionScoped
@Named
@Controller( controllerJsp = "ManageBlogs.jsp", controllerPath = "jsp/admin/plugins/blog/", right = "BLOG_MANAGEMENT", securityTokenEnabled = true )
public class BlogJspBean extends ManageBlogJspBean
{
    private static final long serialVersionUID = 9149742923528515045L;

    // Templates
    private static final String TEMPLATE_MANAGE_BLOGS = "/admin/plugins/blog/manage_blogs.html";
    private static final String TEMPLATE_CREATE_BLOG = "/admin/plugins/blog/create_blog.html";
    private static final String TEMPLATE_MODIFY_BLOG = "/admin/plugins/blog/modify_blog.html";
    private static final String TEMPLATE_HISTORY_BLOG = "admin/plugins/blog/history_blog.html";
    private static final String TEMPLATE_PREVIEW_BLOG = "admin/plugins/blog/preview_blog.html";
    private static final String TEMPLATE_DIFF_BLOG = "admin/plugins/blog/diff_blog.html";

    // Parameters
    protected static final String PARAMETER_ID_BLOG = "id";
    protected static final String PARAMETER_VERSION_BLOG = "blog_version";
    protected static final String PARAMETER_VERSION_BLOG2 = "blog_version2";
    protected static final String PARAMETER_CONTENT_LABEL = "content_label";
    protected static final String PARAMETER_HTML_CONTENT = "html_content";
    protected static final String PARAMETER_EDIT_COMMENT = "edit_comment";
    protected static final String PARAMETER_DESCRIPTION = "description";
    protected static final String PARAMETER_FILE_NAME = "fileName";
    protected static final String PARAMETER_FILE = "file";
    protected static final String PARAMETER_VIEW = "view";
    protected static final String PARAMETER_BUTTON_SEARCH = "button_search";
    protected static final String PARAMETER_BUTTON_RESET = "button_reset";

    protected static final String PARAMETER_SEARCH_TEXT = "search_text";
    protected static final String PARAMETER_UPDATE_ATTACHMENT = "update_attachment";
    protected static final String PARAMETER_TAG = "tag_doc";
    protected static final String PARAMETER_TAG_NAME = "tag_name";
    protected static final String PARAMETER_URL = "url";
    protected static final String PARAMETER_UNPUBLISHED = "unpublished";
    protected static final String PARAMETER_DATE_UPDATE_BLOG_AFTER = "dateUpdateBlogAfter";
    protected static final String PARAMETER_DATE_UPDATE_BLOG_BEFOR = "dateUpdateBlogBefor";

    protected static final String PARAMETER_TAG_TO_REMOVE = "tag_remove";
    protected static final String PARAMETER_SHAREABLE = "shareable";
    protected static final String PARAMETER_PRIORITY = "tag_priority";
    protected static final String PARAMETER_TAG_ACTION = "tagAction";
    protected static final String PARAMETER_ACTION_BUTTON = "button";
    protected static final String PARAMETER_UPDATE = "update";
    protected static final String PARAMETER_TYPE_ID = "idType";
    protected static final String PARAMETER_CONTENT_ID = "idContent";
    protected static final String PARAMETER_CONTENT_ACTION = "contentAction";
    protected static final String PARAMETER_INFO_MESSAGE = "info_message";
    protected static final String PARAMETER_TO_ARCHIVE = "to_archive";
    protected static final String PARAMETER_DISPLAY_TOC = "display_toc";
    protected static final String PARAMETER_DISPLAY_RELATED = "display_related";
    protected static final String PARAMETER_MAX_RELATED = "max_related";

    protected static final String PARAMETER_SELECTED_BLOGS = "select_blog_id";
    protected static final String PARAMETER_SELECTED_BLOG_ACTION = "select_blog_action";
    protected static final String PARAMETER_SELECTED_BLOG_IDS_LIST = "selected_blogs_list";


    // Properties for page titles
    private static final String PROPERTY_PAGE_TITLE_MANAGE_BLOG = "blog.manage_blogs.pageTitle";
    private static final String PROPERTY_PAGE_TITLE_MODIFY_BLOG = "blog.modify_blog.pageTitle";
    private static final String PROPERTY_PAGE_TITLE_CREATE_BLOG = "blog.create_blog.pageTitle";
    private static final String PROPERTY_PAGE_TITLE_HISTORY_BLOG = "blog.history_blog.pageTitle";
    private static final String PROPERTY_PAGE_TITLE_PREVIEW_BLOG = "blog.preview_blog.pageTitle";
    private static final String PROPERTY_PAGE_TITLE_DIFF_BLOG = "blog.diff_blog.pageTitle";
    protected static final String PROPERTY_USE_UPLOAD_IMAGE_PLUGIN = "use_upload_image_plugin";

    // Markers
    protected static final String MARK_BLOG_LIST = "blog_list";
    protected static final String MARK_BLOG_VERSION_LIST = "blog_version_list";
    protected static final String MARK_BLOG = "blog";
    protected static final String MARK_WEBAPP_URL = "webapp_url";
    protected static final String MARK_IS_CHECKED = "is_checked";
    protected static final String MARK_CURRENT_USER = "current_user";
    protected static final String MARK_ID_BLOG = "id";
    protected static final String MARK_SEARCH_TEXT = "search_text";
    protected static final String MARK_DIFF = "blog_diff";
    protected static final String MARK_BLOG2 = "blog2";
    protected static final String MARK_LIST_ALLTAG = "list_alltag";
    protected static final String MARK_LIST_TAG = "list_tag";
    protected static final String MARK_LIST_IMAGE_TYPE = "image_type";
    protected static final String MARK_SORTED_ATTRIBUTE = "sorted_attribute_name";
    protected static final String MARK_TAG = "tags";
    protected static final String MARK_USE_UPLOAD_IMAGE_PLUGIN = "is_crop_image";
    protected static final String MARK_PERMISSION_CREATE_BLOG = "permission_manage_create_blog";
    protected static final String MARK_PERMISSION_MODIFY_BLOG = "permission_manage_modify_blog";
    protected static final String MARK_PERMISSION_PUBLISH_BLOG = "permission_manage_publish_blog";
    protected static final String MARK_PERMISSION_DELETE_BLOG = "permission_manage_delete_blog";
    protected static final String MARK_PERMISSION_ARCHIVE_BLOG = "permission_manage_archive_blog";
    private static final String MARK_NUMBER_MANDATORY_TAGS = "number_mandatory_tags";
    private static final String MARK_STATUS_FILTER = "status_filter";

    private static final String JSP_MANAGE_BLOGS = "jsp/admin/plugins/blog/ManageBlogs.jsp";

    // Properties
    private static final String PROPERTY_DEFAULT_LIST_ITEM_PER_PAGE = "blog.listItems.itemsPerPage";
    private static final String MESSAGE_CONFIRM_REMOVE_BLOG = "blog.message.confirmRemoveBlog";
    private static final String MESSAGE_ERROR_DOCUMENT_IS_ACTIVE = "blog.message.errorDocumentIsActive";
    private static final String MESSAGE_CONFIRM_REMOVE_HISTORY_BLOG = "blog.message.confirmRemoveHistoryBlog";
    private static final String ACCESS_DENIED_MESSAGE = "portal.message.user.accessDenied";
    private static final String MESSAGE_CONFIRM_ARCHIVE_BLOG = "blog.message.confirmArchiveBlog";
    private static final String MESSAGE_CONFIRM_ARCHIVE_PUBLISHED_BLOG = "blog.message.confirmArchivePublishedBlog";
    private static final String MESSAGE_CONFIRM_ARCHIVE_MULTIPLE_BLOGS = "blog.message.confirmArchiveMultipleBlogs";
    private static final String MESSAGE_CONFIRM_ARCHIVE_MULTIPLE_PUBLISHED_BLOGS = "blog.message.confirmArchiveMultiplePublishedBlogs";
    private static final String MESSAGE_ERROR_DOCUMENT_IS_PUBLISHED = "blog.message.errorDocumentIsPublished";
    private static final String MESSAGE_CONFIRM_UNARCHIVE_MULTIPLE_BLOGS = "blog.message.confirmUnarchiveMultipleBlogs";
    private static final String MESSAGE_CONFIRM_UNARCHIVE_BLOG= "blog.message.confirmUnarchiveBlog";
    private static final String MESSAGE_CONFIRM_REMOVE_MULTIPE_BLOGS = "blog.message.confirmRemoveMultipleBlogs";

    private static final String INFO_BLOG_UNARCHIVED = "blog.info.blog.blogUnarchived";
    private static final String INFO_MULTIPLE_BLOGS_UNARCHIVED = "blog.info.blog.multipleBlogsUnarchived";
    private static final String INFO_BLOG_ARCHIVED = "blog.info.blog.blogArchived";
    private static final String INFO_MULTIPLE_BLOGS_ARCHIVED = "blog.info.blog.multipleBlogsArchived";
    // Validations
    private static final String VALIDATION_ATTRIBUTES_PREFIX = "blog.model.entity.blog.attribute.";

    // Views
    protected static final String VIEW_MANAGE_BLOGS = "manageBlogs";
    private static final String VIEW_CREATE_BLOG = "createBlog";
    private static final String VIEW_MODIFY_BLOG = "modifyBlog";
    private static final String VIEW_HISTORY_BLOG = "historyBlog";
    private static final String VIEW_PREVIEW_BLOG = "previewBlog";
    private static final String VIEW_DIFF_BLOG = "diffBlog";

    // Actions
    private static final String ACTION_CREATE_BLOG = "createBlog";
    private static final String ACTION_MODIFY_BLOG = "modifyBlog";
    private static final String ACTION_REMOVE_BLOG = "removeBlog";
    private static final String ACTION_CONFIRM_REMOVE_BLOG = "confirmRemoveBlog";
    private static final String ACTION_ADD_TAG = "addTag";
    private static final String ACTION_REMOVE_TAG = "removeTag";
    private static final String ACTION_UPDATE_PRIORITY_TAG = "updatePriorityTag";
    private static final String ACTION_ADD_FILE_CONTENT = "addContent";
    private static final String ACTION_REMOVE_FILE_CONTENT = "deleteContent";
    private static final String ACTION_UPDATE_PRIORITY_FILE_CONTENT = "updatePriorityContent";
    private static final String ACTION_UPDATE_CONTENT_TYPE = "updateContentType";
    private static final String ACTION_DUPLICATE_BLOG = "duplicateBlog";
    private static final String ACTION_REMOVE_HISTORY_BLOG = "removeHistoryBlog";
    private static final String ACTION_CONFIRM_REMOVE_HISTORY_BLOG = "confirmRemoveHistoryBlog";
    private static final String ACTION_UPDATE_ARCHIVE_MULTIPLE_BLOGS = "updateArchiveMultipleBlogs";
    private static final String ACTION_REMOVE_MULTIPLE_BLOGS = "removeMultipleBlogs";
    private static final String ACTION_EXECUTE_SELECTED_ACTION = "form_checkbox_action";
    private static final String ACTION_CONFIRM_REMOVE_MULTIPLE_BLOGS = "confirmRemoveMultipleBlogs";
    private static final String ACTION_CONFIRM_ARCHIVE_BLOGS = "confirmArchiveBlogs";
    private static final String ACTION_CONFIRM_UNARCHIVE_BLOGS = "confirmUnarchiveBlogs";

    // Infos
    private static final String INFO_BLOG_CREATED = "blog.info.blog.created";
    private static final String INFO_BLOG_UPDATED = "blog.info.blog.updated";
    private static final String INFO_BLOG_REMOVED = "blog.info.blog.removed";
    private static final String BLOG_LOCKED = "blog.message.blogLocked";
    private static final String INFO_HISTORY_BLOG_REMOVED = "blog.info.history.blog.removed";
    private static final String INFO_MULTIPLE_BLOGS_REMOVED = "blog.info.blog.multipleBlogsRemoved";

    // Errors
    private static final String ERROR_HISTORY_BLOG_CANT_REMOVE_ORIGINAL = "blog.error.history.blog.cantRemoveOriginal";
    private static final String ERROR_HISTORY_BLOG_NOT_REMOVED = "blog.error.history.blog.notRemoved";
    private static final String MESSAGE_ERROR_MANDATORY_TAGS = "blog.message.errorMandatoryTags";

    private static final String ERROR_ACTION_EXECUTION_FAILED = "blog.message.error.action.executionFailed";
    private static final String ERROR_ACTION_NOT_FOUND = "blog.message.error.action.notFound";
    private static final String ERROR_BLOG_NOT_FOUND = "blog.message.error.blogNotFound";
    // Filter Marks
    protected static final String MARK_BLOG_FILTER_LIST = "blog_filter_list";
    protected static final String MARK_BLOG_FILTER_NAME = "Nom";
    protected static final String MARK_BLOG_FILTER_DATE = "Date";
    protected static final String MARK_BLOG_FILTER_USER = "Utilisateur";
    protected static final String MARK_PAGINATOR = "paginator";
    protected static final String MARK_NB_ITEMS_PER_PAGE = "nb_items_per_page";
    protected static final String MARK_ASC_SORT = "asc_sort";
    protected static final String MARK_DATE_UPDATE_BLOG_AFTER = "dateUpdateBlogAfter";
    protected static final String MARK_DATE_UPDATE_BLOG_BEFOR = "dateUpdateBlogBefor";
    protected static final String MARK_UNPUBLISHED = "unpublished";
    protected static final String MARK_LIST_BLOG_CONTRIBUTORS = "list_blog_contributors";
    protected static final String MARK_ACTUAL_BLOG_VERSION = "actual_blog_version";

    public static final String CONSTANT_DUPLICATE_BLOG_NAME = "Copie de ";
    private static final String RIGHT_MANAGE_BLOG = "BLOG_MANAGEMENT";
    private static final String RESPONSE_ACCESS_DENIED = "ACCESS_DENIED";

    private static final String RESPONSE_BLOG_LOCKED = "BLOG_LOCKED";
    private static final String RESPONSE_SUCCESS = "SUCCESS";
    private static final String RESPONSE_FAILURE = "FAILURE";

    // Session variable to store working values
    private static Map<Integer, BlogLock> _mapLockBlog = new ConcurrentHashMap<>( );
    protected Blog _blog;
    protected boolean _bIsChecked = false;
    protected String _strSearchText;
    protected int _nIsUnpublished;
    protected String _dateUpdateBlogAfter;
    protected String _dateUpdateBlogBefor;
    protected String _strCurrentPageIndex;
    protected int _nItemsPerPage;
    protected int _nDefaultItemsPerPage;
    protected boolean _bIsSorted = false;
    protected String _strSortedAttributeName;
    protected Boolean _bIsAscSort;
    protected String [ ] _strTag;
    private List<Integer> _listSelectedBlogIds = new ArrayList<>( );


    // Session variable to store working values
    @Inject
    private BlogServiceSession _blogServiceSession;

    /**
     * Build the Manage View
     *
     * @param request
     *            The HTTP request
     * @return The page
     */
    @View( value = VIEW_MANAGE_BLOGS, defaultView = true, securityTokenAction = ACTION_EXECUTE_SELECTED_ACTION )
    public String getManageBlogs( HttpServletRequest request )
    {
        _blog = null;
        _strCurrentPageIndex = AbstractPaginator.getPageIndex( request, AbstractPaginator.PARAMETER_PAGE_INDEX, _strCurrentPageIndex );
        _nDefaultItemsPerPage = AppPropertiesService.getPropertyInt( PROPERTY_DEFAULT_LIST_ITEM_PER_PAGE, 50 );
        _nItemsPerPage = AbstractPaginator.getItemsPerPage( request, AbstractPaginator.PARAMETER_ITEMS_PER_PAGE, _nItemsPerPage, _nDefaultItemsPerPage );
        // SORT
        String strSortedAttributeName = request.getParameter( MARK_SORTED_ATTRIBUTE );
        String strAscSort;
        SimpleDateFormat isoDateFormat = new SimpleDateFormat("yyyy-MM-dd");
        AdminUser user = AdminUserService.getAdminUser( request );
        List<Integer> listBlogsId = new ArrayList<>( );
        String strButtonSearch = request.getParameter( PARAMETER_BUTTON_SEARCH );
        String strButtonReset = request.getParameter( PARAMETER_BUTTON_RESET );
        String strUnpublished = request.getParameter(PARAMETER_UNPUBLISHED);



        if ( strButtonSearch != null )
        {
            // CURRENT USER
            _bIsChecked = request.getParameter( MARK_CURRENT_USER ) != null;
            _strSearchText = request.getParameter( PARAMETER_SEARCH_TEXT );
            _strTag = request.getParameterValues( PARAMETER_TAG );
            _dateUpdateBlogAfter = request.getParameter( PARAMETER_DATE_UPDATE_BLOG_AFTER );
            _dateUpdateBlogBefor = request.getParameter( PARAMETER_DATE_UPDATE_BLOG_BEFOR );
            if (StringUtils.isNotBlank(strUnpublished))
            {
                _nIsUnpublished = Integer.parseInt( strUnpublished );
            }
            else
            {
                _nIsUnpublished = 0;
            }
        }
        else
        {
            if ( strButtonReset != null )
            {
                _bIsChecked = false;
                _strSearchText = null;
                _strTag = null;
                _dateUpdateBlogAfter = null;
                _dateUpdateBlogBefor = null;
                _nIsUnpublished = 0;
            }
        }
        if ( StringUtils.isNotBlank( _strSearchText ) || ( _strTag != null && _strTag.length > 0 ) || _bIsChecked || _nIsUnpublished > 0
                || StringUtils.isNotBlank( _dateUpdateBlogAfter ) || StringUtils.isNotBlank( _dateUpdateBlogBefor ) )
        {
            BlogSearchFilter filter = new BlogSearchFilter( );
            if ( StringUtils.isNotBlank( _strSearchText ) )
            {
                filter.setKeywords( BlogUtils.removeAccents( _strSearchText ) );
            }
            if ( !ArrayUtils.isEmpty( _strTag ) )
            {
                filter.setTag( _strTag );
            }
            if ( _bIsChecked )
            {
                filter.setUser( user.getAccessCode( ) );
            }
            if(_nIsUnpublished == 3)
            {
                filter.setIsArchived(true);
            }
            else
            {
                filter.setIsArchived( false );
            }
            filter.setIsUnpulished(_nIsUnpublished);

            if ( StringUtils.isNotBlank( _dateUpdateBlogAfter ) )
            {
                try {
                    filter.setUpdateDateAfter( isoDateFormat.parse(_dateUpdateBlogAfter)) ;
                } catch (ParseException e) {
                    AppLogService.error( "Bad Date Format for indexed item: " + e.getMessage( ) );
                }
            }
            if ( StringUtils.isNotBlank( _dateUpdateBlogBefor ) )
            {
                try {
                    filter.setUpdateDateBefor( isoDateFormat.parse( _dateUpdateBlogBefor ) ) ;
                } catch ( ParseException e ) {
                    AppLogService.error( "Bad Date Format for indexed item: " + e.getMessage( ) );
                }
            }

            BlogSearchService.getInstance( ).getSearchResults( filter, listBlogsId );

        }
        else
        {
            listBlogsId = BlogHome.getIdBlogsList( );
        }

        LocalizedPaginator<Integer> paginator = new LocalizedPaginator<>( (List<Integer>) listBlogsId, _nItemsPerPage, getHomeUrl( request ),
                AbstractPaginator.PARAMETER_PAGE_INDEX, _strCurrentPageIndex, getLocale( ) );

        List<Blog> listDocuments = new ArrayList<>( );
        HashMap<Integer, List<String>> mapContributors = new HashMap<>( );
        for ( Integer documentId : paginator.getPageItems( ) )
        {
            Blog document = BlogService.getInstance( ).findByPrimaryKeyWithoutBinaries( documentId );

            if ( document != null )
            {
                if ( _mapLockBlog.containsKey( document.getId( ) ) && !_mapLockBlog.get( document.getId( ) ).getSessionId( )
                        .equals( request.getSession( ).getId( ) ) )
                {

                    document.setLocked( true );
                }
                listDocuments.add( document );
                List<String> listContributors = BlogHome.getUsersEditedBlogVersions( document.getId( ) );
                mapContributors.put( document.getId( ), listContributors );
            }
        }

        if ( strSortedAttributeName != null || _bIsSorted )
        {
            if ( strSortedAttributeName == null )
            {
                strSortedAttributeName = _strSortedAttributeName;
            }
            strAscSort = request.getParameter( MARK_ASC_SORT );

            boolean bIsAscSort = Boolean.parseBoolean( strAscSort );
            if ( strAscSort == null )
            {
                bIsAscSort = _bIsAscSort;
            }

            Collections.sort( listDocuments, new AttributeComparator( strSortedAttributeName, bIsAscSort ) );

            _bIsSorted = true;

            _strSortedAttributeName = strSortedAttributeName;
            _bIsAscSort = bIsAscSort;
        }
        boolean bPermissionCreate = RBACService.isAuthorized( Blog.PROPERTY_RESOURCE_TYPE, RBAC.WILDCARD_RESOURCES_ID, Blog.PERMISSION_CREATE,
                (User) getUser( ) );
        boolean bPermissionModify = RBACService.isAuthorized( Blog.PROPERTY_RESOURCE_TYPE, RBAC.WILDCARD_RESOURCES_ID, Blog.PERMISSION_MODIFY,
                (User) getUser( ) );
        boolean bPermissionDelete = RBACService.isAuthorized( Blog.PROPERTY_RESOURCE_TYPE, RBAC.WILDCARD_RESOURCES_ID, Blog.PERMISSION_DELETE,
                (User) getUser( ) );
        boolean bPermissionPublish = RBACService.isAuthorized( Blog.PROPERTY_RESOURCE_TYPE, RBAC.WILDCARD_RESOURCES_ID, Blog.PERMISSION_PUBLISH,
                (User) getUser( ) );
        boolean bPermissionArchive = RBACService.isAuthorized( Blog.PROPERTY_RESOURCE_TYPE, RBAC.WILDCARD_RESOURCES_ID, Blog.PERMISSION_ARCHIVE,
                (User) getUser( ) );

        HttpSession session = request.getSession();

        Map<String, Object> model = getModel( );
        if( session.getAttribute(PARAMETER_INFO_MESSAGE  ) != null )
        {
            Locale locale = request.getLocale( );
            String messageKey = request.getSession().getAttribute(PARAMETER_INFO_MESSAGE).toString();
            model.put( PARAMETER_INFO_MESSAGE, I18nService.getLocalizedString( messageKey, locale ) );
            session.removeAttribute(PARAMETER_INFO_MESSAGE);
        } else {
            model.put( PARAMETER_INFO_MESSAGE, null );
        }

        model.put( MARK_STATUS_FILTER, _nIsUnpublished );
        model.put( MARK_BLOG_LIST, listDocuments );
        model.put( MARK_PAGINATOR, paginator );
        model.put( MARK_BLOG_FILTER_LIST, getBlogFilterList( ) );
        model.put( MARK_LIST_TAG, TagHome.getTagsReferenceList( ) );
        model.put( MARK_WEBAPP_URL, AppPathService.getBaseUrl( request ) );
        model.put( MARK_IS_CHECKED, _bIsChecked );
        model.put( MARK_SEARCH_TEXT, _strSearchText );
        model.put( MARK_NB_ITEMS_PER_PAGE, "" + _nItemsPerPage );
        model.put( MARK_TAG, _strTag );
        model.put( MARK_DATE_UPDATE_BLOG_AFTER, _dateUpdateBlogAfter );
        model.put( MARK_DATE_UPDATE_BLOG_BEFOR, _dateUpdateBlogBefor );
        model.put( MARK_UNPUBLISHED, _nIsUnpublished );
        model.put( MARK_LIST_BLOG_CONTRIBUTORS, mapContributors );
        model.put( MARK_PERMISSION_CREATE_BLOG, bPermissionCreate );
        model.put( MARK_PERMISSION_MODIFY_BLOG, bPermissionModify );
        model.put( MARK_PERMISSION_DELETE_BLOG, bPermissionDelete );
        model.put( MARK_PERMISSION_PUBLISH_BLOG, bPermissionPublish );
        model.put(BlogParameterService.MARK_DEFAULT_NUMBER_MANDATORY_TAGS, BlogParameterService.getInstance().getNumberMandatoryTags() );
        model.put( MARK_PERMISSION_ARCHIVE_BLOG, bPermissionArchive );
        putLinkTokens( request, model, ACTION_DUPLICATE_BLOG, ACTION_EXECUTE_SELECTED_ACTION );


        return getPage( PROPERTY_PAGE_TITLE_MANAGE_BLOG, TEMPLATE_MANAGE_BLOGS, model );
    }

    /**
     * Return View history page
     *
     * @param request
     *            The request
     * @return the hostory page
     */
    @View( value = VIEW_HISTORY_BLOG )
    public String getHistoryBlog( HttpServletRequest request ) throws AccessDeniedException
    {
        _blog = null;
        int nId = NumberUtils.toInt( request.getParameter( PARAMETER_ID_BLOG ), -1 );
        if ( nId < 0 || !RBACService.isAuthorized( Blog.PROPERTY_RESOURCE_TYPE, String.valueOf( nId ), Blog.PERMISSION_VIEW, (User) getUser( ) ) )
        {
            throw new AccessDeniedException( UNAUTHORIZED );
        }
        List<Blog> listBlogsVersions = BlogHome.getBlogsVersionsList( nId );

        UrlItem urlHistory = new UrlItem( JSP_MANAGE_BLOGS );
        urlHistory.addParameter( PARAMETER_VIEW, VIEW_HISTORY_BLOG );
        urlHistory.addParameter( PARAMETER_ID_BLOG, nId );

        Map<String, Object> model = getPaginatedListModel( request, MARK_BLOG_LIST, listBlogsVersions, urlHistory.getUrl( ) );

        model.put( MARK_ID_BLOG, nId );

        return getPage( PROPERTY_PAGE_TITLE_HISTORY_BLOG, TEMPLATE_HISTORY_BLOG, model );
    }

    /**
     * Manages the removal of a blog's version from its history
     *
     * @param request
     *            The Http request
     * @return the html code for the removal's confirmation page
     * @throws AccessDeniedException
     */
    @Action( value = ACTION_CONFIRM_REMOVE_HISTORY_BLOG, securityTokenAction = ACTION_REMOVE_HISTORY_BLOG, securityTokenDisabled = true )
    public String getconfirmRemoveHistoryBlog( HttpServletRequest request ) throws AccessDeniedException
    {
        String strId = request.getParameter( PARAMETER_ID_BLOG );
        int nId = Integer.parseInt( strId );
        String strVersion = request.getParameter( PARAMETER_VERSION_BLOG );

        if ( !RBACService.isAuthorized( Blog.PROPERTY_RESOURCE_TYPE, strId, Blog.PERMISSION_DELETE, (User) getUser( ) ) )
        {
            throw new AccessDeniedException( UNAUTHORIZED );
        }

        UrlItem url = new UrlItem( getActionUrl( ACTION_REMOVE_HISTORY_BLOG ) );
        url.addParameter( PARAMETER_ID_BLOG, nId );
        url.addParameter( PARAMETER_VERSION_BLOG, strVersion );

        String strMessageUrl = AdminMessageService.getMessageUrl( request, MESSAGE_CONFIRM_REMOVE_HISTORY_BLOG, url.getUrl( ), AdminMessage.TYPE_CONFIRMATION );

        return redirect( request, strMessageUrl );
    }

    /**
     * Handles the removal of a blog's version
     *
     * @param request
     *            The Http request
     * @return the jsp URL to display the page to manage the blog's versions
     */
    @Action( ACTION_REMOVE_HISTORY_BLOG )
    public String doRemoveHistoryBlog( HttpServletRequest request )
    {
        String strBlogId = request.getParameter( PARAMETER_ID_BLOG );
        int nBlogId = Integer.parseInt( strBlogId );
        String strVersion = request.getParameter( PARAMETER_VERSION_BLOG );
        int nVersion = -1;

        // Make sure the version number is valid, and that the original version ( 1 ) is not being removed somehow
        if ( StringUtils.isNumeric( strVersion ) )
        {
            nVersion = Integer.parseInt( strVersion );
            if ( nVersion == 1 )
            {
                // If a request to delete the original version was made, redirect the user and display an error message
                addError( ERROR_HISTORY_BLOG_CANT_REMOVE_ORIGINAL, getLocale( ) );
                return redirect( request, VIEW_HISTORY_BLOG, PARAMETER_ID_BLOG, nBlogId );
            }
        }
        else
        {
            // In case the version number is not valid
            addError( ERROR_HISTORY_BLOG_NOT_REMOVED, getLocale( ) );
            AppLogService.error( "Plugin Blog: Can't delete invalid version {} for blog ID {}", strVersion, strBlogId );
            return redirect( request, VIEW_HISTORY_BLOG, PARAMETER_ID_BLOG, nBlogId );
        }

        if ( RBACService.isAuthorized( Blog.PROPERTY_RESOURCE_TYPE, strBlogId, Blog.PERMISSION_DELETE, (User) getUser( ) ) )
        {
            Blog blog = BlogService.getInstance( ).loadBlog( nBlogId );

            // Check if the blog's current version is the one being removed
            if ( blog.getVersion( ) == nVersion )
            {
                // Check if this blog is being modified by another user
                if ( checkLockBlog( nBlogId, request.getSession( ).getId( ) ) )
                {
                    // Inform the user that the blog is locked by another user and redirect to the blog's history view
                    UrlItem url = new UrlItem( getViewFullUrl( VIEW_HISTORY_BLOG ) );
                    url.addParameter( PARAMETER_ID_BLOG, nBlogId );
                    String strMessageUrl = AdminMessageService.getMessageUrl( request, BLOG_LOCKED, url.getUrl( ), AdminMessage.TYPE_STOP );
                    return redirect( request, strMessageUrl );
                }
                // Check if this blog is currently published
                List<BlogPublication> docPublication = BlogPublicationHome.getDocPublicationByIdDoc( nBlogId );
                if ( CollectionUtils.isNotEmpty( docPublication ) || BlogHome.findByPrimaryKey( nBlogId ).isArchived() )
                {
                    // Inform the user that the blog is currently published and redirect to the blog's history view
                    UrlItem url = new UrlItem( getViewFullUrl( VIEW_HISTORY_BLOG ) );
                    url.addParameter( PARAMETER_ID_BLOG, nBlogId );
                    String strMessageUrl = AdminMessageService.getMessageUrl( request, MESSAGE_ERROR_DOCUMENT_IS_PUBLISHED, url.getUrl( ),
                            AdminMessage.TYPE_STOP );
                    return redirect( request, strMessageUrl );
                }
                // Delete the current version of the blog and revert to its previous version
                BlogService.getInstance( ).revertBlogToPreviousVersion( blog );
            }
            else
            {
                // Delete an older version of the blog
                BlogService.getInstance( ).deleteBlogVersion( nBlogId, nVersion );
            }
            addInfo( INFO_HISTORY_BLOG_REMOVED, getLocale( ) );
        }
        return redirect( request, VIEW_HISTORY_BLOG, PARAMETER_ID_BLOG, nBlogId );
    }

    /**
     * Returns the form to create a blog
     *
     * @param request
     *            The Http request
     * @return the html code of the blog form
     * @throws AccessDeniedException
     */
    @View( VIEW_CREATE_BLOG )
    public String getCreateBlog( HttpServletRequest request ) throws AccessDeniedException
    {

        if ( !RBACService.isAuthorized( Blog.PROPERTY_RESOURCE_TYPE, RBAC.WILDCARD_RESOURCES_ID, Blog.PERMISSION_CREATE, (User) getUser( ) ) )
        {
            throw new AccessDeniedException( UNAUTHORIZED );
        }

        boolean bResumeCreation = ( _blog != null ) && ( _blog.getId( ) == 0 );
        _blog = bResumeCreation ? _blog : new Blog( );
        _blogServiceSession.saveBlogInSession( request.getSession( ), _blog );
        _blog.getTag( ).sort( ( tg1, tg2 ) -> tg1.getPriority( ) - tg2.getPriority( ) );

        String useCropImage = DatastoreService.getDataValue( PROPERTY_USE_UPLOAD_IMAGE_PLUGIN, "false" );
        Map<String, Object> model = getModel( );

        boolean bPermissionCreate = RBACService.isAuthorized( Tag.PROPERTY_RESOURCE_TYPE, RBAC.WILDCARD_RESOURCES_ID, Tag.PERMISSION_CREATE,
                (User) getUser( ) );
        AdminUser user = AdminUserService.getAdminUser( request );
        if ( bResumeCreation )
        {
            List<DocContent> listDocContent = _blogServiceSession.getDocContentFromSession( request.getSession( ), user );
            _blog.setDocContent( ( listDocContent != null ) ? listDocContent : new ArrayList<>( ) );
        }
        else
        {
            _blogServiceSession.removeDocContentFromSession( request.getSession( ), user );
        }

        ReferenceList allTag = TagHome.getTagsReferenceList( );
        allTag.sort( Comparator.comparing(ReferenceItem::getName , String.CASE_INSENSITIVE_ORDER ) );

        ReferenceList tagList = getTageList( );
        tagList.sort( Comparator.comparing(ReferenceItem::getName , String.CASE_INSENSITIVE_ORDER ) );

        model.put(BlogParameterService.MARK_DEFAULT_NUMBER_MANDATORY_TAGS, BlogParameterService.getInstance().getNumberMandatoryTags() );
        model.put( MARK_LIST_IMAGE_TYPE, DocContentHome.getListContentType( ) );
        model.put( MARK_PERMISSION_CREATE_TAG, bPermissionCreate );
        model.put( MARK_BLOG, _blog );
        model.put( MARK_LIST_ALLTAG , allTag );
        model.put( MARK_LIST_TAG, tagList );
        model.put( MARK_WEBAPP_URL, AppPathService.getBaseUrl( request ) );
        model.put( MARK_USE_UPLOAD_IMAGE_PLUGIN, Boolean.parseBoolean( useCropImage ) );
        model.put( BlogAjaxTokenService.MARK_AJAX_TOKEN, BlogAjaxTokenService.getToken( request ) );
        fillEditorParameters( model );

        return getPage( PROPERTY_PAGE_TITLE_CREATE_BLOG, TEMPLATE_CREATE_BLOG, model );
    }

    /**
     * Process the data capture form of a new blog
     *
     * @param request
     *            The Http Request
     * @return The Jsp URL of the process result
     */
    @Action( ACTION_CREATE_BLOG )
    public String doCreateBlog( HttpServletRequest request )
    {

        if ( RBACService.isAuthorized( Blog.PROPERTY_RESOURCE_TYPE, RBAC.WILDCARD_RESOURCES_ID, Blog.PERMISSION_CREATE, (User) getUser( ) ) )
        {
            // get the docContent from the session
            AdminUser user = AdminUserService.getAdminUser( request );
            List<DocContent> listDocContent = _blogServiceSession.getDocContentFromSession(request.getSession(), user);
            String strAction = request.getParameter( PARAMETER_ACTION_BUTTON );
            // the fields typed in the form first: the author, the dates and the version are set by the server after them
            populate( _blog, request );
            _blog.setCreationDate( getSqlDate( ) );
            _blog.setUpdateDate( getSqlDate( ) );
            _blog.setUser( AdminUserService.getAdminUser( request ).getAccessCode( ) );
            _blog.setUserCreator( AdminUserService.getAdminUser( request ).getAccessCode( ) );
            _blog.setVersion( 1 );
            _blog.setAttachedPortletId( 0 );
            _blog.setArchived( false );
            _blog.setDocContent( listDocContent );
            _blog.setDisplayToc( request.getParameter( PARAMETER_DISPLAY_TOC ) != null );
            _blog.setDisplayRelated( request.getParameter( PARAMETER_DISPLAY_RELATED ) != null );

            // Check constraints
            if ( !validateBean( _blog, VALIDATION_ATTRIBUTES_PREFIX ) )
            {
                return redirectView( request, VIEW_CREATE_BLOG );
            }
            // Check if the number of mandatory tags is respected
            int nNumberMandatoryTags = BlogParameterService.getInstance().getNumberMandatoryTags();
            if (nNumberMandatoryTags  > _blog.getTag( ).size( ) )
            {
                addError( MESSAGE_ERROR_MANDATORY_TAGS, getLocale( ) );
                return redirectView( request, VIEW_CREATE_BLOG );
            }

            BlogService.getInstance( ).createBlog( _blog, _blog.getDocContent( ) );
            _blogServiceSession.removeDocContentFromSession( request.getSession( ), user );

            if ( strAction != null && strAction.equals( PARAMETER_UPDATE ) )
            {

                return redirect( request, VIEW_MODIFY_BLOG, PARAMETER_ID_BLOG, _blog.getId( ) );
            }

            addInfo( INFO_BLOG_CREATED, getLocale( ) );
        }
        return redirectView( request, VIEW_MANAGE_BLOGS );
    }

    /**
     * Return Json if the tag is added
     *
     * @param request
     *            The request
     * @return Json The Json success or echec
     */
    @Action( ACTION_ADD_TAG )
    public String doAddTag( HttpServletRequest request )
    {
        String strIdTag = request.getParameter( PARAMETER_TAG );
        int nIdBlog = NumberUtils.toInt( request.getParameter( PARAMETER_ID_BLOG ), -1 );
        String strRefused = checkAjaxRequest( request, nIdBlog );
        if ( strRefused != null )
        {
            return strRefused;
        }
        String nIdSession = request.getSession( ).getId( );
        _blog = _blogServiceSession.getBlogFromSession( request.getSession( ), nIdBlog );
        if ( _blog == null )
        {
            return JsonUtil.buildJsonResponse( new JsonResponse( RESPONSE_BLOG_LOCKED ) );
        }
        if ( _mapLockBlog.get( nIdBlog ) != null && _mapLockBlog.get( nIdBlog ).getSessionId( ).equals( nIdSession ) )
        {

            lockBlog( nIdBlog, request.getSession( ).getId( ) );
        }
        else
            if ( _blog.getId( ) != 0 )
            {

                return JsonUtil.buildJsonResponse( new JsonResponse( RESPONSE_BLOG_LOCKED ) );
            }

        if ( RBACService.isAuthorized( Tag.PROPERTY_RESOURCE_TYPE, strIdTag, Tag.PERMISSION_CREATE, (User) getUser( ) ) )
        {

            String strTagName = request.getParameter( PARAMETER_TAG_NAME );

            Tag tag = new Tag( Integer.parseInt( strIdTag ), _blog.getTag( ).size( ) + 1 );
            tag.setName( strTagName );

            _blog.addTag( tag );

            return JsonUtil.buildJsonResponse( new JsonResponse( RESPONSE_SUCCESS ) );
        }
        return JsonUtil.buildJsonResponse( new JsonResponse( RESPONSE_FAILURE ) );

    }

    /**
     * Return Json if the tag is removed
     *
     * @param request
     * @return Json The Json success or echec
     */
    @Action( ACTION_REMOVE_TAG )
    public String doRemoveTag( HttpServletRequest request )
    {
        String strIdTag = request.getParameter( PARAMETER_TAG );
        int nIdBlog = NumberUtils.toInt( request.getParameter( PARAMETER_ID_BLOG ), -1 );
        String strRefused = checkAjaxRequest( request, nIdBlog );
        if ( strRefused != null )
        {
            return strRefused;
        }
        String nIdSession = request.getSession( ).getId( );
        _blog = _blogServiceSession.getBlogFromSession( request.getSession( ), nIdBlog );
        if ( _blog == null )
        {
            return JsonUtil.buildJsonResponse( new JsonResponse( RESPONSE_BLOG_LOCKED ) );
        }
        if ( _mapLockBlog.get( nIdBlog ) != null && _mapLockBlog.get( nIdBlog ).getSessionId( ).equals( nIdSession ) )
        {

            lockBlog( nIdBlog, request.getSession( ).getId( ) );
        }
        else
            if ( _blog.getId( ) != 0 )
            {

                return JsonUtil.buildJsonResponse( new JsonResponse( RESPONSE_BLOG_LOCKED ) );
            }

        if ( RBACService.isAuthorized( Tag.PROPERTY_RESOURCE_TYPE, strIdTag, Tag.PERMISSION_DELETE, (User) getUser( ) ) )
        {
            Tag tag = _blog.getTag( ).stream( ).filter( tg -> tg.getIdTag( ) == Integer.parseInt( strIdTag ) ).collect( Collectors.toList( ) ).get( 0 );
            _blog.deleteTag( tag );

            List<Tag> listTag = _blog.getTag( ).stream( ).map( ( Tag tg ) -> {
                if ( ( tg.getPriority( ) > tag.getPriority( ) ) )
                {
                    tg.setPriority( tg.getPriority( ) - 1 );
                }
                return tg;
            } ).collect( Collectors.toList( ) );

            _blog.setTag( listTag );
            return JsonUtil.buildJsonResponse( new JsonResponse( RESPONSE_SUCCESS ) );
        }
        return JsonUtil.buildJsonResponse( new JsonResponse( RESPONSE_FAILURE ) );

    }

    /**
     * Return Json if the tag is updated
     *
     * @param request
     * @return Json The Json success or echec
     */
    @Action( ACTION_UPDATE_PRIORITY_TAG )
    public String doUpdatePriorityTag( HttpServletRequest request )
    {
        Tag tg = null;
        Tag tagMove = null;
        int nPriorityToSet = 0;
        int nPriority = 0;

        String strIdTag = request.getParameter( PARAMETER_TAG );
        String strAction = request.getParameter( PARAMETER_TAG_ACTION );
        int nIdBlog = NumberUtils.toInt( request.getParameter( PARAMETER_ID_BLOG ), -1 );
        String strRefused = checkAjaxRequest( request, nIdBlog );
        if ( strRefused != null )
        {
            return strRefused;
        }
        String nIdSession = request.getSession( ).getId( );
        _blog = _blogServiceSession.getBlogFromSession( request.getSession( ), nIdBlog );
        if ( _blog == null )
        {
            return JsonUtil.buildJsonResponse( new JsonResponse( RESPONSE_BLOG_LOCKED ) );
        }
        if ( _mapLockBlog.get( nIdBlog ) != null && _mapLockBlog.get( nIdBlog ).getSessionId( ).equals( nIdSession ) )
        {

            lockBlog( nIdBlog, request.getSession( ).getId( ) );
        }
        else
            if ( _blog.getId( ) != 0 )
            {

                return JsonUtil.buildJsonResponse( new JsonResponse( RESPONSE_BLOG_LOCKED ) );
            }

        for ( Tag tag : _blog.getTag( ) )
        {
            if ( tag.getIdTag( ) == Integer.parseInt( strIdTag ) )
            {
                tg = tag;
                nPriorityToSet = tag.getPriority( );
                nPriority = tag.getPriority( );
            }
        }
        for ( Tag tag : _blog.getTag( ) )
        {
            if ( strAction.equals( "moveUp" ) && tag.getPriority( ) == nPriority - 1 )
            {
                tagMove = tag;
                tagMove.setPriority( tagMove.getPriority( ) + 1 );
                nPriorityToSet = nPriority - 1;

            }
            else
                if ( strAction.equals( "moveDown" ) && tag.getPriority( ) == nPriority + 1 )
                {
                    tagMove = tag;
                    tagMove.setPriority( tagMove.getPriority( ) - 1 );
                    nPriorityToSet = nPriority + 1;

                }
        }
        tg.setPriority( nPriorityToSet );

        if ( tagMove != null )
        {

            return JsonUtil.buildJsonResponse( new JsonResponse( String.valueOf( tagMove.getIdTag( ) ) ) );

        }
        return JsonUtil.buildJsonResponse( new JsonResponse( String.valueOf( tg.getIdTag( ) ) ) );

    }

    /**
     * Manages the removal form of a blog whose identifier is in the http request
     *
     * @param request
     *            The Http request
     * @return the html code to confirm
     * @throws AccessDeniedException
     */
    @Action( value = ACTION_CONFIRM_REMOVE_BLOG, securityTokenAction = ACTION_REMOVE_BLOG, securityTokenDisabled = true )
    public String getConfirmRemoveBlog( HttpServletRequest request ) throws AccessDeniedException
    {

        String strId = request.getParameter( PARAMETER_ID_BLOG );
        int nId = Integer.parseInt( strId );
        if ( !RBACService.isAuthorized( Blog.PROPERTY_RESOURCE_TYPE, strId, Blog.PERMISSION_DELETE, (User) getUser( ) ) )
        {
            throw new AccessDeniedException( UNAUTHORIZED );
        }
        if ( checkLockBlog( nId, request.getSession( ).getId( ) ) )
        {

            UrlItem url = new UrlItem( getActionUrl( VIEW_MANAGE_BLOGS ) );
            String strMessageUrl = AdminMessageService.getMessageUrl( request, BLOG_LOCKED, url.getUrl( ), AdminMessage.TYPE_STOP );
            return redirect( request, strMessageUrl );

        }

        UrlItem url = new UrlItem( getActionUrl( ACTION_REMOVE_BLOG ) );
        url.addParameter( PARAMETER_ID_BLOG, nId );

        String strMessageUrl = AdminMessageService.getMessageUrl( request, MESSAGE_CONFIRM_REMOVE_BLOG, url.getUrl( ), AdminMessage.TYPE_CONFIRMATION );

        return redirect( request, strMessageUrl );
    }

    /**
     * Handles the removal form of a blog
     *
     * @param request
     *            The Http request
     * @return the jsp URL to display the form to manage blog
     */
    @Action( ACTION_REMOVE_BLOG )
    public String doRemoveBlog( HttpServletRequest request )
    {
        String strId = request.getParameter( PARAMETER_ID_BLOG );

        int nId = Integer.parseInt( strId );

        if ( RBACService.isAuthorized( Blog.PROPERTY_RESOURCE_TYPE, strId, Blog.PERMISSION_DELETE, (User) getUser( ) ) )
        {

            if ( checkLockBlog( nId, request.getSession( ).getId( ) ) )
            {

                UrlItem url = new UrlItem( getActionUrl( VIEW_MANAGE_BLOGS ) );
                String strMessageUrl = AdminMessageService.getMessageUrl( request, BLOG_LOCKED, url.getUrl( ), AdminMessage.TYPE_STOP );
                return redirect( request, strMessageUrl );

            }

            List<BlogPublication> docPublication = BlogPublicationHome.getDocPublicationByIdDoc( nId );

            if ( CollectionUtils.isNotEmpty( docPublication ) || !BlogHome.findByPrimaryKey( nId ).isArchived( ) )
            {
                UrlItem url = new UrlItem( getActionUrl( VIEW_MANAGE_BLOGS ) );
                String strMessageUrl = AdminMessageService.getMessageUrl( request, MESSAGE_ERROR_DOCUMENT_IS_ACTIVE, url.getUrl( ), AdminMessage.TYPE_STOP );

                return redirect( request, strMessageUrl );
            }
            BlogService.getInstance( ).deleteBlog( nId );
            _blogServiceSession.removeBlogFromSession( request.getSession( ), nId );
            unLockBlog( nId );

            ExtendableResourceRemovalListenerService.doRemoveResourceExtentions( Blog.PROPERTY_RESOURCE_TYPE, String.valueOf( nId ) );

            HttpSession session = request.getSession();
            session.setAttribute( PARAMETER_INFO_MESSAGE,  INFO_BLOG_REMOVED);
        }
        return redirectView( request, VIEW_MANAGE_BLOGS );
    }

    @Action( ACTION_DUPLICATE_BLOG )
    public String doDuplicateBlog( HttpServletRequest request ) throws AccessDeniedException
    {

        if ( !RBACService.isAuthorized( Blog.PROPERTY_RESOURCE_TYPE, RBAC.WILDCARD_RESOURCES_ID, Blog.PERMISSION_CREATE, (User) getUser( ) ) )
        {
            throw new AccessDeniedException( UNAUTHORIZED );
        }

        int nIdBlog = NumberUtils.toInt( request.getParameter( PARAMETER_ID_BLOG ), -1 );
        // a copy gives the content of the post: the permission to view it is needed
        if ( !RBACService.isAuthorized( Blog.PROPERTY_RESOURCE_TYPE, String.valueOf( nIdBlog ), Blog.PERMISSION_VIEW, (User) getUser( ) ) )
        {
            throw new AccessDeniedException( UNAUTHORIZED );
        }
        Blog blogToDuplicate = BlogService.getInstance( ).loadBlog( nIdBlog );
        if ( blogToDuplicate == null )
        {
            addError( ERROR_BLOG_NOT_FOUND, getLocale( ) );
            return redirectView( request, VIEW_MANAGE_BLOGS );
        }
        _blog = blogToDuplicate;

        Timestamp sqlDate = getSqlDate( );

        _blog.setContentLabel( CONSTANT_DUPLICATE_BLOG_NAME + _blog.getContentLabel( ) );
        _blog.setCreationDate( sqlDate );
        _blog.setUpdateDate( sqlDate );
        _blog.setUser( AdminUserService.getAdminUser( request ).getAccessCode( ) );
        _blog.setUserCreator( AdminUserService.getAdminUser( request ).getAccessCode( ) );
        _blog.setVersion( 1 );
        _blog.setAttachedPortletId( 0 );

        // the copy gets its own attachments: a shared row would be deleted for both posts when one of them removes it
        if ( _blog.getDocContent( ) != null )
        {
            for ( DocContent docContent : _blog.getDocContent( ) )
            {
                DocContentHome.create( docContent );
            }
        }

        BlogService.getInstance( ).createBlog( _blog, _blog.getDocContent( ) );

        return redirectView( request, VIEW_MANAGE_BLOGS );
    }

    /**
     * Returns the form to update info about a blog
     *
     * @param request
     *            The Http request
     * @return The HTML form to update info
     * @throws AccessDeniedException
     */
    @View( VIEW_MODIFY_BLOG )
    public String getModifyBlog( HttpServletRequest request ) throws AccessDeniedException
    {
        String strId = request.getParameter( PARAMETER_ID_BLOG );

        if ( !RBACService.isAuthorized( Blog.PROPERTY_RESOURCE_TYPE, strId, Blog.PERMISSION_MODIFY, (User) getUser( ) ) )
        {
            throw new AccessDeniedException( UNAUTHORIZED );
        }
        int nId;
        try
        {
            nId = Integer.parseInt( strId );
        }
        catch ( NumberFormatException e )
        {
            return redirectBlogNotFound( request );
        }
        String strResetVersion = request.getParameter( PARAMETER_VERSION_BLOG );
        String useCropImage = DatastoreService.getDataValue( PROPERTY_USE_UPLOAD_IMAGE_PLUGIN, "false" );
        String sessionId = request.getSession( ).getId( );
        Map<String, Object> model = getModel( );

        int nVersion = -1;
        if ( strResetVersion != null )
        {
            nVersion = Integer.parseInt( strResetVersion );
            Blog blogVersion = BlogHome.findVersion( nId, nVersion );
            if ( blogVersion == null )
            {
                return redirectBlogNotFound( request );
            }
            _blog = blogVersion;
            // display options are not versioned: copy them from the current blog_blog row
            Blog currentBlog = BlogService.getInstance( ).loadBlog( nId );
            if ( currentBlog != null )
            {
                _blog.setDisplayToc( currentBlog.isDisplayToc( ) );
                _blog.setDisplayRelated( currentBlog.isDisplayRelated( ) );
                _blog.setMaxRelated( currentBlog.getMaxRelated( ) );
            }
            _blogServiceSession.saveBlogInSession( request.getSession( ), _blog );
        }
        else
        {
            Blog actualBlog = BlogService.getInstance( ).loadBlog( nId );
            List<Blog> listLastVersions = BlogHome.getLastBlogVersionsList( nId, 1 );
            if ( actualBlog == null || CollectionUtils.isEmpty( listLastVersions ) )
            {
                return redirectBlogNotFound( request );
            }
            Blog lastVersion = listLastVersions.get( 0 );

            // compare if content title, description or content are differents from the last version and actual version (the version that visitors could see if the blog is published)
            if ( !actualBlog.getContentLabel( ).equals( lastVersion.getContentLabel( ) ) || !actualBlog.getDescription( ).equals( lastVersion.getDescription( ) ) )
            {
                // get the actual version number that visitors could see so that the user can choose to reset to this version
               Timestamp actualVersionUpdateDate = actualBlog.getUpdateDate();
               int actualVersion = BlogHome.getActualVersionNumber( actualVersionUpdateDate,nId );
               model.put( MARK_ACTUAL_BLOG_VERSION, actualVersion );
            }
            lastVersion.setDocContent( actualBlog.getDocContent() );
            // display options are not versioned: copy them from the current blog_blog row
            lastVersion.setDisplayToc( actualBlog.isDisplayToc( ) );
            lastVersion.setDisplayRelated( actualBlog.isDisplayRelated( ) );
            lastVersion.setMaxRelated( actualBlog.getMaxRelated( ) );
          _blog = lastVersion;
            _blogServiceSession.saveBlogInSession( request.getSession( ), _blog );

        }

        if ( checkLockBlog( nId, sessionId ) )
        {

            UrlItem url = new UrlItem( getActionUrl( VIEW_MANAGE_BLOGS ) );
            String strMessageUrl = AdminMessageService.getMessageUrl( request, BLOG_LOCKED, url.getUrl( ), AdminMessage.TYPE_STOP );
            return redirect( request, strMessageUrl );
        }
        for ( HttpSession httpSession : BlogSessionListner.getMapSession( ).values( ) )
        {

            if ( !httpSession.getId( ).equals( sessionId ) )
            {

                _blogServiceSession.removeBlogFromSession( httpSession, nId );
            }
        }

        lockBlog( nId, sessionId );

        _blog.getTag( ).sort( ( tg1, tg2 ) -> tg1.getPriority( ) - tg2.getPriority( ) );
        _blog.getDocContent( ).sort( ( dc1, dc2 ) -> dc1.getPriority( ) - dc2.getPriority( ) );

        boolean bPermissionCreate = RBACService.isAuthorized( Tag.PROPERTY_RESOURCE_TYPE, RBAC.WILDCARD_RESOURCES_ID, Tag.PERMISSION_CREATE,
                (User) getUser( ) );
        boolean bPermissionToPublish = RBACService.isAuthorized( Blog.PROPERTY_RESOURCE_TYPE, RBAC.WILDCARD_RESOURCES_ID, Blog.PERMISSION_PUBLISH,
                (User) getUser( ) );

        ReferenceList allTag = TagHome.getTagsReferenceList( );
        allTag.sort( Comparator.comparing(ReferenceItem::getName , String.CASE_INSENSITIVE_ORDER ) );

        ReferenceList tagList = getTageList( );
        tagList.sort( Comparator.comparing(ReferenceItem::getName , String.CASE_INSENSITIVE_ORDER ) );

        model.put( MARK_LIST_IMAGE_TYPE, DocContentHome.getListContentType( ) );
        model.put( MARK_PERMISSION_CREATE_TAG, bPermissionCreate );
        model.put( MARK_PERMISSION_PUBLISH_BLOG, bPermissionToPublish );
        model.put( MARK_BLOG, _blog );
        model.put( MARK_LIST_ALLTAG , allTag );
        model.put( MARK_LIST_TAG, tagList );
        model.put( MARK_USE_UPLOAD_IMAGE_PLUGIN, Boolean.parseBoolean( useCropImage ) );
        model.put( MARK_WEBAPP_URL, AppPathService.getBaseUrl( request ) );
        model.put(BlogParameterService.MARK_DEFAULT_NUMBER_MANDATORY_TAGS, BlogParameterService.getInstance().getNumberMandatoryTags() );
        model.put( BlogAjaxTokenService.MARK_AJAX_TOKEN, BlogAjaxTokenService.getToken( request ) );
        fillEditorParameters( model );

        ExtendableResourcePluginActionManager.fillModel( request, getUser( ), model, String.valueOf( nId ), Blog.PROPERTY_RESOURCE_TYPE );

        return getPage( PROPERTY_PAGE_TITLE_MODIFY_BLOG, TEMPLATE_MODIFY_BLOG, model );
    }

    /**
     * Put the editor parameters of the plugin in the model of the blog editing screens
     *
     * @param model
     *            The model
     */
    private void fillEditorParameters( Map<String, Object> model )
    {
        BlogParameterService parameterService = BlogParameterService.getInstance( );
        model.put( BlogParameterService.MARK_BLOG_EDITOR, parameterService.getBlogEditor( ) );
        model.put( BlogParameterService.MARK_USE_CONTENT_TYPE, parameterService.isUseContentType( ) );
        model.put( BlogParameterService.MARK_ACCEPTED_FILE_TYPES, parameterService.getAcceptedFileTypes( ) );
    }

    /**
     * Process the change form of a blog
     *
     * @param request
     *            The Http request
     * @return The Jsp URL of the process result
     */
    @Action( ACTION_MODIFY_BLOG )
    public String doModifyBlog( HttpServletRequest request )
    {

        String strId = request.getParameter( PARAMETER_ID_BLOG );
        String strAction = request.getParameter( PARAMETER_ACTION_BUTTON );
        int nId = Integer.parseInt( strId );
        String strHtmlContent = request.getParameter( PARAMETER_HTML_CONTENT );
        String strEditComment = request.getParameter( PARAMETER_EDIT_COMMENT );
        String strContentLabel = request.getParameter( PARAMETER_CONTENT_LABEL );
        String strDescription = request.getParameter( PARAMETER_DESCRIPTION );
        String strShareable = request.getParameter( PARAMETER_SHAREABLE );
        String strUrl = request.getParameter( PARAMETER_URL );
        String strDisplayToc = request.getParameter( PARAMETER_DISPLAY_TOC );
        String strDisplayRelated = request.getParameter( PARAMETER_DISPLAY_RELATED );
        String strMaxRelated = request.getParameter( PARAMETER_MAX_RELATED );

        if ( RBACService.isAuthorized( Blog.PROPERTY_RESOURCE_TYPE, strId, Blog.PERMISSION_MODIFY, (User) getUser( ) ) )
        {
            _blog = _blogServiceSession.getBlogFromSession( request.getSession( ), nId );
            if ( checkLockBlog( Integer.parseInt( strId ), request.getSession( ).getId( ) ) || _blog == null )
            {

                UrlItem url = new UrlItem( getActionUrl( VIEW_MANAGE_BLOGS ) );
                String strMessageUrl = AdminMessageService.getMessageUrl( request, BLOG_LOCKED, url.getUrl( ), AdminMessage.TYPE_STOP );
                return redirect( request, strMessageUrl );
            }
            Blog latestVersionBlog = BlogService.getInstance( ).loadBlog( nId );

            _blog.setContentLabel( strContentLabel );
            _blog.setDescription( strDescription );
            _blog.setShareable( Boolean.parseBoolean( strShareable ) );
            _blog.setHtmlContent( strHtmlContent );
            _blog.setEditComment( strEditComment );
            _blog.setUpdateDate( getSqlDate( ) );
            _blog.setUser( AdminUserService.getAdminUser( request ).getAccessCode( ) );
            _blog.setUrl( strUrl );
            _blog.setDisplayToc( strDisplayToc != null );
            _blog.setDisplayRelated( strDisplayRelated != null );
            if ( strMaxRelated != null && !strMaxRelated.isEmpty( ) )
            {
                try
                {
                    _blog.setMaxRelated( Integer.parseInt( strMaxRelated ) );
                }
                catch ( NumberFormatException e )
                {
                    _blog.setMaxRelated( 3 );
                }
            }

            // Check constraints
            if ( !validateBean( _blog, VALIDATION_ATTRIBUTES_PREFIX ) )
            {
                return redirect( request, VIEW_MODIFY_BLOG, PARAMETER_ID_BLOG, _blog.getId( ) );
            }

            // Check if the number of mandatory tags is respected
            int nNumberMandatoryTags = BlogParameterService.getInstance().getNumberMandatoryTags();
            if (nNumberMandatoryTags > _blog.getTag( ).size( ) )
            {
                addError( MESSAGE_ERROR_MANDATORY_TAGS, getLocale( ) );
                return redirect( request, VIEW_MODIFY_BLOG, PARAMETER_ID_BLOG, _blog.getId( ) );
            }

            if ( strAction != null && strAction.equals( PARAMETER_UPDATE ) && RBACService.isAuthorized( Blog.PROPERTY_RESOURCE_TYPE, strId, Blog.PERMISSION_PUBLISH, (User) getUser( ) ) )
            {
                _blog.setVersion( latestVersionBlog.getVersion( ) + 1 );
                BlogHome.update( _blog );
                BlogService.getInstance( ).updateBlog( _blog, _blog.getDocContent( ) );
                _blogServiceSession.removeBlogFromSession( request.getSession( ), nId );
                unLockBlog( nId );
                addInfo( INFO_BLOG_UPDATED, getLocale( ) );
            }
            else
            {
                _blog.setVersion( latestVersionBlog.getVersion( ) + 1 );
                if ( isOnline( nId ) && !RBACService.isAuthorized( Blog.PROPERTY_RESOURCE_TYPE, strId, Blog.PERMISSION_PUBLISH, (User) getUser( ) ) )
                {
                    // the files and the tags of a post online are not versioned: they are changed with the permission to publish only
                    _blog.setTag( latestVersionBlog.getTag( ) );
                    BlogService.getInstance( ).updateBlog( _blog, null );
                }
                else
                {
                    BlogService.getInstance( ).updateBlog( _blog, _blog.getDocContent( ) );
                }
                _blog = latestVersionBlog;
                _blog.setVersion( latestVersionBlog.getVersion( ) + 1 );
                BlogHome.update( _blog );
                _blogServiceSession.removeBlogFromSession( request.getSession( ), nId );
                unLockBlog( nId );
                return redirect( request, VIEW_MODIFY_BLOG, PARAMETER_ID_BLOG, _blog.getId( ) );
            }
        }
        return redirectView( request, VIEW_MANAGE_BLOGS );
    }

    /**
     * Redirects to a stop message telling that the blog is not found
     *
     * @param request
     *            The Http request
     * @return The URL of the message
     */
    private String redirectBlogNotFound( HttpServletRequest request )
    {
        String strMessageUrl = AdminMessageService.getMessageUrl( request, ERROR_BLOG_NOT_FOUND, getViewFullUrl( VIEW_MANAGE_BLOGS ), AdminMessage.TYPE_STOP );
        return redirect( request, strMessageUrl );
    }

    /**
     * Returns the preview of an blog
     *
     * @param request
     *            The Http request
     * @return The HTML form to update info
     */
    @View( VIEW_PREVIEW_BLOG )
    public String getPreviewBlog( HttpServletRequest request ) throws AccessDeniedException
    {
        int nId = NumberUtils.toInt( request.getParameter( PARAMETER_ID_BLOG ), -1 );
        if ( nId < 0 )
        {
            return redirectBlogNotFound( request );
        }
        if ( !RBACService.isAuthorized( Blog.PROPERTY_RESOURCE_TYPE, String.valueOf( nId ), Blog.PERMISSION_VIEW, (User) getUser( ) ) )
        {
            throw new AccessDeniedException( UNAUTHORIZED );
        }
        String strVersion = request.getParameter( PARAMETER_VERSION_BLOG );
        int nVersion = -1;
        if ( strVersion != null )
        {
            nVersion = NumberUtils.toInt( strVersion, -1 );
            if ( nVersion < 0 )
            {
                return redirectBlogNotFound( request );
            }
        }

        Blog blog;
        if ( strVersion != null )
        {
            blog = BlogHome.findVersion( nId, nVersion );
        }
        else
        {
            blog = BlogService.getInstance( ).loadBlog( nId );
        }
        if ( blog == null )
        {
            return redirectBlogNotFound( request );
        }
        blog.setBlogPublication( BlogPublicationHome.getDocPublicationByIdDoc( nId ) );

        Map<String, Object> model = getModel( );
        model.put( MARK_LIST_TAG, TagHome.getTagsReferenceList( ) );

        model.put( MARK_BLOG, blog );

        ExtendableResourcePluginActionManager.fillModel( request, getUser( ), model, String.valueOf( nId ), Blog.PROPERTY_RESOURCE_TYPE );

        return getPage( PROPERTY_PAGE_TITLE_PREVIEW_BLOG, TEMPLATE_PREVIEW_BLOG, model );
    }

    /**
     * Returns the diff of two blog versions
     *
     * @param request
     *            The Http request
     * @return The HTML form to update info
     */
    @View( VIEW_DIFF_BLOG )
    public String getDiffBlog( HttpServletRequest request ) throws AccessDeniedException
    {
        int nId = NumberUtils.toInt( request.getParameter( PARAMETER_ID_BLOG ), -1 );
        if ( nId < 0 )
        {
            return redirectBlogNotFound( request );
        }
        if ( !RBACService.isAuthorized( Blog.PROPERTY_RESOURCE_TYPE, String.valueOf( nId ), Blog.PERMISSION_VIEW, (User) getUser( ) ) )
        {
            throw new AccessDeniedException( UNAUTHORIZED );
        }
        String strVersion = request.getParameter( PARAMETER_VERSION_BLOG );
        int nVersion = -1;
        if ( strVersion != null )
        {
            nVersion = NumberUtils.toInt( strVersion, -1 );
            if ( nVersion < 0 )
            {
                return redirectBlogNotFound( request );
            }
        }
        String strVersion2 = request.getParameter( PARAMETER_VERSION_BLOG2 );

        Blog blog;
        if ( strVersion != null )
        {
            blog = BlogHome.findVersion( nId, nVersion );
        }
        else
        {
            blog = BlogHome.findByPrimaryKey( nId );
        }
        if ( blog == null )
        {
            return redirectBlogNotFound( request );
        }

        int nVersion2 = blog.getVersion( ) - 1;
        if ( strVersion2 != null )
        {
            nVersion2 = NumberUtils.toInt( strVersion2, -1 );
            if ( nVersion2 < 0 )
            {
                return redirectBlogNotFound( request );
            }
        }

        Blog blog2 = BlogHome.findVersion( nId, nVersion2 );
        if ( blog2 == null )
        {
            blog2 = BlogHome.findByPrimaryKey( nId );
        }

        if ( blog2.getVersion( ) > blog.getVersion( ) )
        {
            Blog tmp = blog2;
            blog2 = blog;
            blog = tmp;
        }

        String strDiff = null;
        HtmlCleaner cleaner = new HtmlCleaner( );
        try
        {
            SAXTransformerFactory tf = (SAXTransformerFactory) TransformerFactory.newInstance( );
            TransformerHandler result = tf.newTransformerHandler( );
            result.getTransformer( ).setOutputProperty( OutputKeys.OMIT_XML_DECLARATION, "yes" );
            StringWriter resultWriter = new StringWriter( );
            result.setResult( new StreamResult( resultWriter ) );
            Locale locale = getLocale( );

            // The contents are rich text typed by the editors: sanitized as richText() writes them, the diff built from them is markup
            DomTreeBuilder oldHandler = new DomTreeBuilder( );
            cleaner.cleanAndParse( new InputSource( new ByteArrayInputStream( RichTextContentService.getContent( blog2.getHtmlContent( ) ).getBytes( StandardCharsets.UTF_8 ) ) ),
                    oldHandler );
            TextNodeComparator leftComparator = new TextNodeComparator( oldHandler, locale );

            DomTreeBuilder newHandler = new DomTreeBuilder( );
            cleaner.cleanAndParse( new InputSource( new ByteArrayInputStream( RichTextContentService.getContent( blog.getHtmlContent( ) ).getBytes( StandardCharsets.UTF_8 ) ) ),
                    newHandler );
            TextNodeComparator rightComparator = new TextNodeComparator( newHandler, locale );

            HtmlSaxDiffOutput output = new HtmlSaxDiffOutput( result, "" );
            HTMLDiffer differ = new HTMLDiffer( output );
            differ.diff( leftComparator, rightComparator );

            strDiff = resultWriter.toString( );
        }
        catch( Exception e )
        {
            AppLogService.error( "Error generating daisy diff for blog {}:{}; versions ({},{})", nId, blog.getContentLabel( ), blog.getVersion( ), blog2.getVersion( ), e );
        }

        List<Blog> listBlogsVersions = BlogHome.getBlogsVersionsList( nId );

        Map<String, Object> model = getModel( );
        model.put( MARK_BLOG, blog );
        model.put( MARK_BLOG2, blog2 );
        model.put( MARK_DIFF, HtmlMarkup.of( strDiff ) );
        model.put( MARK_BLOG_VERSION_LIST, listBlogsVersions );

        return getPage( PROPERTY_PAGE_TITLE_DIFF_BLOG, TEMPLATE_DIFF_BLOG, model );
    }

    /**
     *
     * Added docContent to the htmlDoc content list
     *
     * @param request
     *            The Http request
     * @return
     */
    @Action( ACTION_ADD_FILE_CONTENT )
    public String addContent( HttpServletRequest request )
    {
        int nIdBlog = 0;
        if( request.getParameter( PARAMETER_ID_BLOG ) != null && !request.getParameter( PARAMETER_ID_BLOG ).equals( "0" ) )
        {
            nIdBlog = NumberUtils.toInt( request.getParameter( PARAMETER_ID_BLOG ), -1 );
        }
        String strRefused = checkAjaxRequest( request, nIdBlog );
        if ( strRefused != null )
        {
            return strRefused;
        }
        if( nIdBlog != 0 )
        {
            String nIdSession = request.getSession( ).getId( );
            _blog = _blogServiceSession.getBlogFromSession( request.getSession( ), nIdBlog );

            if ( _blog == null )
            {
                return JsonUtil.buildJsonResponse( new JsonResponse( RESPONSE_BLOG_LOCKED ) );
            }
            if ( _mapLockBlog.get( nIdBlog ) != null && _mapLockBlog.get( nIdBlog ).getSessionId( ).equals( nIdSession ) )
            {

                lockBlog( nIdBlog, request.getSession( ).getId( ) );
            }
            else
                if ( _blog.getId( ) != 0 )
                {

                    return JsonUtil.buildJsonResponse( new JsonResponse( RESPONSE_BLOG_LOCKED ) );
                }
        }

        MultipartItem file = ((MultipartHttpServletRequest) request).getFile(PARAMETER_FILE);


        String strFileName = request.getParameter( PARAMETER_FILE_NAME );
        String strFileType = request.getParameter( "fileType" );


        DocContent docContent = new DocContent( );
        docContent.setBinaryValue( file.get() );
        docContent.setValueContentType( file.getContentType() );
        docContent.setTextValue( strFileName );

        if ( StringUtils.isNumeric( strFileType ) )
        {

            ContentType contType = new ContentType( );
            contType.setIdContentType( Integer.parseInt( strFileType ) );
            docContent.setContentType( contType );
        }
        String[] results;
        if( nIdBlog != 0 )
        {
            int priority = _blog.getDocContent( ).size( ) + 1;
            docContent.setPriority( priority );
            _blog.addContent( docContent );
            DocContentHome.create( docContent );
            DocContentHome.insertInBlog( nIdBlog, docContent.getId(), priority);
            results = new String [ ] {
                    strFileName, String.valueOf( docContent.getId( ) )
            };
        }
        else {
            // save the docContent in the session
            User user = AdminUserService.getAdminUser( request );
            int _nDocContentInSession = 1;
            if( _blogServiceSession.getDocContentFromSession( request.getSession( ), user ) != null && !_blogServiceSession.getDocContentFromSession( request.getSession( ), user ).isEmpty( ) )
            {
                _nDocContentInSession = _blogServiceSession.getDocContentFromSession( request.getSession( ), user ).size( ) + 1;
            }
            DocContentHome.create( docContent );
            _blog.addContent( docContent );
            docContent.setPriority( _nDocContentInSession );
            _blogServiceSession.saveBlogInSession( request.getSession( ), docContent, user );
            results = new String [ ] {
                    strFileName, String.valueOf( docContent.getId() )
            };

        }

        return JsonUtil.buildJsonResponse( new JsonResponse( results ) );

    }

    /**
     * delete docContent in the htmlDoc content list
     *
     * @param request
     *            The Http request
     * @return
     */
    @Action( ACTION_REMOVE_FILE_CONTENT )
    public String removeContent( HttpServletRequest request )
    {

        int nIdDoc = Integer.parseInt( request.getParameter( PARAMETER_CONTENT_ID ) );
        int nIdBlog = 0;
        String nIdSession = request.getSession( ).getId( );
        if( request.getParameter( PARAMETER_ID_BLOG ) != null && !request.getParameter( PARAMETER_ID_BLOG ).equals( "0" ) )
        {
            nIdBlog = NumberUtils.toInt( request.getParameter( PARAMETER_ID_BLOG ), -1 );
        }
        String strRefused = checkAjaxRequest( request, nIdBlog );
        if ( strRefused != null )
        {
            return strRefused;
        }
        if( nIdBlog != 0 )
        {
            _blog = _blogServiceSession.getBlogFromSession( request.getSession( ), nIdBlog );

            if ( _blog == null )
            {
                return JsonUtil.buildJsonResponse( new JsonResponse( RESPONSE_BLOG_LOCKED ) );
            }
            if ( _mapLockBlog.get( nIdBlog ) != null && _mapLockBlog.get( nIdBlog ).getSessionId( ).equals( nIdSession ) )
            {

                lockBlog( nIdBlog, request.getSession( ).getId( ) );
            }
            else
                if ( _blog.getId( ) != 0 )
                {

                    return JsonUtil.buildJsonResponse( new JsonResponse( RESPONSE_BLOG_LOCKED ) );
                }

            DocContent docCont = _blog.getDocContent( ).stream( ).filter( dc -> dc.getId( ) == nIdDoc ).collect( Collectors.toList( ) ).get( 0 );
            List<DocContent> listDocs = _blog.getDocContent( ).stream( ).map( ( DocContent dc ) -> {
                if ( ( dc.getPriority( ) > docCont.getPriority( ) ) && ( docCont.getId( ) != dc.getId( ) ) )
                {

                    dc.setPriority( dc.getPriority( ) - 1 );
                }
                return dc;
            } ).collect( Collectors.toList( ) );

            _blog.setDocContent( listDocs );
            _blog.deleteDocContent( nIdDoc );
            DocContentHome.removeInBlogById( nIdDoc );
            DocContentHome.removeById( nIdDoc );
        }
        else
        {
            // remove the docContent in the session
            User user = AdminUserService.getAdminUser( request );
            DocContent docContent = _blogServiceSession.getDocContentFromSession( request.getSession( ), user ).stream( ).filter( dc -> dc.getId( ) == nIdDoc ).collect( Collectors.toList( ) ).get( 0 );
            _blogServiceSession.removeDocContentFromSession( request.getSession( ), docContent, user );
            DocContentHome.removeById( nIdDoc );
        }
        return JsonUtil.buildJsonResponse( new JsonResponse( nIdDoc ) );

    }

    /**
     * Return Json if the the content is updated
     *
     * @param request
     * @return Json The Json success or echec
     */
    @Action( ACTION_UPDATE_PRIORITY_FILE_CONTENT )
    public String doUpdatePriorityContent( HttpServletRequest request )
    {
        DocContent docCont = null;
        DocContent docContMove = null;
        int nPriorityToSet = 0;
        int nPriority = 0;

        String strIdDocContent = request.getParameter( PARAMETER_CONTENT_ID );
        String strAction = request.getParameter( PARAMETER_CONTENT_ACTION );
        int nIdBlog = 0;
        String nIdSession = request.getSession( ).getId( );
        if( request.getParameter( PARAMETER_ID_BLOG ) != null && !request.getParameter( PARAMETER_ID_BLOG ).equals( "0" ) )
        {
            nIdBlog = NumberUtils.toInt( request.getParameter( PARAMETER_ID_BLOG ), -1 );
        }
        String strRefused = checkAjaxRequest( request, nIdBlog );
        if ( strRefused != null )
        {
            return strRefused;
        }
        if( nIdBlog != 0 )
        {
            _blog = _blogServiceSession.getBlogFromSession( request.getSession( ), nIdBlog );
            if ( _blog == null )
            {
                return JsonUtil.buildJsonResponse( new JsonResponse( RESPONSE_BLOG_LOCKED ) );
            }
            if ( _mapLockBlog.get( nIdBlog ) != null && _mapLockBlog.get( nIdBlog ).getSessionId( ).equals( nIdSession ) )
            {

                lockBlog( nIdBlog, request.getSession( ).getId( ) );
            }
            else
                if ( _blog.getId( ) != 0 )
                {

                    return JsonUtil.buildJsonResponse( new JsonResponse( RESPONSE_BLOG_LOCKED ) );
                }
        }
        else
        {
            List<DocContent> listDocContent = _blogServiceSession.getDocContentFromSession( request.getSession( ), AdminUserService.getAdminUser( request ) );
            _blog.setDocContent( listDocContent );
        }
        for ( DocContent dc : _blog.getDocContent( ) )
        {
            if ( dc.getId( ) == Integer.parseInt( strIdDocContent ) )
            {
                docCont = dc;
                nPriorityToSet = dc.getPriority( );
                nPriority = dc.getPriority( );
            }
        }
        for ( DocContent dc : _blog.getDocContent( ) )
        {
            if ( strAction.equals( "moveUp" ) && dc.getPriority( ) == nPriority - 1 )
            {
                docContMove = dc;
                docContMove.setPriority( dc.getPriority( ) + 1 );
                nPriorityToSet = nPriority - 1;

            }
            else
                if ( strAction.equals( "moveDown" ) && dc.getPriority( ) == nPriority + 1 )
                {
                    docContMove = dc;
                    docContMove.setPriority( docContMove.getPriority( ) - 1 );
                    nPriorityToSet = nPriority + 1;

                }
        }
        docCont.setPriority( nPriorityToSet );
        if( nIdBlog == 0 )
        {
            _blogServiceSession.saveBlogInSession( request.getSession( ), docCont, AdminUserService.getAdminUser( request ) );
            if( docContMove != null  ) {
                _blogServiceSession.saveBlogInSession(request.getSession(), docContMove, AdminUserService.getAdminUser( request ) );
            }
        }
        if ( docContMove != null )
        {

            return JsonUtil.buildJsonResponse( new JsonResponse( String.valueOf( docContMove.getId( ) ) ) );

        }
        return JsonUtil.buildJsonResponse( new JsonResponse( String.valueOf( docCont.getId( ) ) ) );

    }

    /**
     *
     * @param request
     * @return
     */
    @Action( ACTION_UPDATE_CONTENT_TYPE )
    public String updateContentType( HttpServletRequest request )
    {

        String strContentTypeId = request.getParameter( PARAMETER_TYPE_ID );
        String strContentId = request.getParameter( PARAMETER_CONTENT_ID );

        int nIdBlog = 0;
        if( request.getParameter( PARAMETER_ID_BLOG ) != null && !request.getParameter( PARAMETER_ID_BLOG ).equals( "0" ) )
        {
            nIdBlog = NumberUtils.toInt( request.getParameter( PARAMETER_ID_BLOG ), -1 );
        }
        String strRefused = checkAjaxRequest( request, nIdBlog );
        if ( strRefused != null )
        {
            return strRefused;
        }

        if( nIdBlog != 0 ) {
            String nIdSession = request.getSession().getId();
            _blog = _blogServiceSession.getBlogFromSession(request.getSession(), nIdBlog);

            if ( _blog == null )
            {
                return JsonUtil.buildJsonResponse( new JsonResponse( RESPONSE_BLOG_LOCKED ) );
            }
            if (_mapLockBlog.get(nIdBlog) != null && _mapLockBlog.get(nIdBlog).getSessionId().equals(nIdSession)) {

                lockBlog(nIdBlog, request.getSession().getId());
            } else if (_blog.getId() != 0) {

                return JsonUtil.buildJsonResponse(new JsonResponse(RESPONSE_BLOG_LOCKED));
            }
        }

        if ( _blog == null )
        {
            return JsonUtil.buildJsonResponse( new JsonResponse( RESPONSE_FAILURE ) );
        }

        for (DocContent content : _blog.getDocContent()) {
            if (strContentId != null && content.getId() == Integer.parseInt(strContentId)) {

                ContentType contType = new ContentType();
                contType.setIdContentType(Integer.parseInt(strContentTypeId));

                content.setContentType(contType);
                DocContentHome.update(content);
                break;
            }
        }

        return JsonUtil.buildJsonResponse( new JsonResponse( RESPONSE_SUCCESS ) );
    }

    /**
     * Set content of the blog
     *
     * @param mRequest
     * @param locale
     * @return the content of the blog
     */

    public DocContent setContent( MultipartHttpServletRequest mRequest, Locale locale )
    {

        MultipartItem fileParameterBinaryValue = mRequest.getFile( "attachment" );

        if ( fileParameterBinaryValue != null ) // If the field is a file
        {

            String strContentType = fileParameterBinaryValue.getContentType( );
            byte [ ] bytes = fileParameterBinaryValue.get( );
            String strFileName = fileParameterBinaryValue.getName( );

            if ( !ArrayUtils.isEmpty( bytes ) )
            {

                DocContent docContent = new DocContent( );
                docContent.setBinaryValue( bytes );
                docContent.setValueContentType( strContentType );
                docContent.setTextValue( strFileName );

                return docContent;
            }

        }

        return null;
    }

    /**
     *
     * @return
     */
    private ReferenceList getBlogFilterList( )
    {
        ReferenceList list = new ReferenceList( );
        list.addItem( MARK_BLOG_FILTER_NAME, "Nom" );
        list.addItem( MARK_BLOG_FILTER_DATE, "Date" );
        list.addItem( MARK_BLOG_FILTER_USER, "Utilisateur" );

        return list;
    }

    /**
     *
     * @return BlogList
     */
    private ReferenceList getTageList( )
    {

        ReferenceList blogList = TagHome.getTagsReferenceList( );

        for ( Tag tg : _blog.getTag( ) )
        {
            blogList.removeIf( item -> item.getCode( ).equals( String.valueOf( tg.getIdTag( ) ) ) );

        }
        return blogList;
    }

    /**
     * Checks an AJAX request of the edition of a post (attachments, tags): the right of the blogs, the request sent by POST with the token of the
     * session, the permission to create a post (new post) or to modify it; the attachments and the tags of a post online are changed with the
     * permission to publish it only, as they are not versioned.
     *
     * @param request
     *            the request
     * @param nIdBlog
     *            the id of the post, 0 for a post being created
     * @return null if the request is allowed, otherwise the JSON of the refusal
     */
    private String checkAjaxRequest( HttpServletRequest request, int nIdBlog )
    {
        AdminUser user = AdminUserService.getAdminUser( request );
        boolean bAllowed = ( user != null ) && user.checkRight( RIGHT_MANAGE_BLOG ) && BlogAjaxTokenService.isValid( request ) && ( nIdBlog >= 0 );

        if ( bAllowed && ( nIdBlog == 0 ) )
        {
            bAllowed = RBACService.isAuthorized( Blog.PROPERTY_RESOURCE_TYPE, RBAC.WILDCARD_RESOURCES_ID, Blog.PERMISSION_CREATE, (User) user );
        }
        else
            if ( bAllowed )
            {
                String strIdBlog = String.valueOf( nIdBlog );
                bAllowed = RBACService.isAuthorized( Blog.PROPERTY_RESOURCE_TYPE, strIdBlog, Blog.PERMISSION_MODIFY, (User) user )
                        && ( !isOnline( nIdBlog ) || RBACService.isAuthorized( Blog.PROPERTY_RESOURCE_TYPE, strIdBlog, Blog.PERMISSION_PUBLISH, (User) user ) );
            }

        if ( bAllowed )
        {
            return null;
        }

        AppLogService.info( "Blog AJAX request refused: user {}, post {}, {} {}", ( user != null ) ? user.getAccessCode( ) : null, nIdBlog,
                request.getMethod( ), request.getRequestURI( ) );
        HttpServletResponse response = LocalVariables.getResponse( );
        if ( response != null )
        {
            response.setStatus( HttpServletResponse.SC_FORBIDDEN );
        }
        return JsonUtil.buildJsonResponse( new ErrorJsonResponse( RESPONSE_ACCESS_DENIED ) );
    }

    /**
     * Tells whether a post is online: published, or to be published, in a portlet
     *
     * @param nIdBlog
     *            the id of the post
     * @return true if the post has a publication
     */
    private static boolean isOnline( int nIdBlog )
    {
        return !BlogPublicationHome.getDocPublicationByIdDoc( nIdBlog ).isEmpty( );
    }

    /**
     * Check if the blog is locked
     *
     * @param nIdBlog
     *            The Id blog
     * @param strIdSession
     *            The Id session
     * @return return true if the blog is locked else false
     */
    private static boolean checkLockBlog( int nIdBlog, String strIdSession )
    {
        return _mapLockBlog.get( nIdBlog ) != null && !_mapLockBlog.get( nIdBlog ).getSessionId( ).equals( strIdSession );
    }


    /**
     * Display the confirmation message before one or multiple selected blog posts are deleted
     *
     * @param request
     *            The Http request
     * @return the html code to confirm the action
     * @throws AccessDeniedException
     */
    @Action( value = ACTION_CONFIRM_REMOVE_MULTIPLE_BLOGS, securityTokenAction = ACTION_REMOVE_MULTIPLE_BLOGS, securityTokenDisabled = true )
    public String getConfirmRemoveMultipleBlogs( HttpServletRequest request ) throws AccessDeniedException
    {
        // Check if the user has the permission to archive a blog
        User user = AdminUserService.getAdminUser( request );
        if ( !RBACService.isAuthorized( Blog.PROPERTY_RESOURCE_TYPE, RBAC.WILDCARD_RESOURCES_ID, Blog.PERMISSION_DELETE, user ) )
        {
            String strMessage = I18nService.getLocalizedString( ACCESS_DENIED_MESSAGE, request.getLocale( ) );
            throw new AccessDeniedException( strMessage );
        }

        _listSelectedBlogIds = getSelectedBlogPostsIds( request );
        if ( _listSelectedBlogIds.isEmpty( ) )
        {
            addError( ERROR_ACTION_EXECUTION_FAILED, getLocale( ) );
            return redirectView( request, VIEW_MANAGE_BLOGS );
        }

        // Check if one of the blog selected is currently locked. Display a message and redirect the user if it's the case
        if ( checkLockMultipleBlogs( request.getSession( ).getId( ) ) )
        {
            UrlItem url = new UrlItem( getActionUrl( VIEW_MANAGE_BLOGS ) );
            String strMessageUrl = AdminMessageService.getMessageUrl( request, BLOG_LOCKED, url.getUrl( ), AdminMessage.TYPE_STOP );
            return redirect( request, strMessageUrl );
        }

        UrlItem url = new UrlItem( getActionUrl( ACTION_REMOVE_MULTIPLE_BLOGS ) );
        url.addParameter( PARAMETER_SELECTED_BLOGS, _listSelectedBlogIds.stream( ).map( String::valueOf ).collect( Collectors.joining( "," ) ) );
        // Check if there's 1 or multiple posts to be removed, to adapt the content of the displayed message
        String confirmationMessage = _listSelectedBlogIds.size( ) > 1 ? MESSAGE_CONFIRM_REMOVE_MULTIPE_BLOGS : MESSAGE_CONFIRM_REMOVE_BLOG;
        if( _listSelectedBlogIds.size( ) > 1 )
        {
            Object [ ] messageArgs = {
                    _listSelectedBlogIds.size( )
            };
            return redirect( request, AdminMessageService.getMessageUrl( request, confirmationMessage, messageArgs, url.getUrl( ), AdminMessage.TYPE_CONFIRMATION ));
        }
        else
        {
            return redirect( request, AdminMessageService.getMessageUrl( request, confirmationMessage, url.getUrl( ), AdminMessage.TYPE_CONFIRMATION ));
        }
    }

    /**
     * Handles the manual delete of multiple blog posts
     *
     * @param request
     *            The Http request
     * @return the jsp URL to display the main blog posts' management view
     * @throws AccessDeniedException
     */
    @Action( ACTION_REMOVE_MULTIPLE_BLOGS )
    public String doRemoveMultipleBlog( HttpServletRequest request ) throws AccessDeniedException
    {
        User user = AdminUserService.getAdminUser( request );
        AdminUser adminUser = AdminUserService.getAdminUser( request );

        if ( !RBACService.isAuthorized( Blog.PROPERTY_RESOURCE_TYPE, RBAC.WILDCARD_RESOURCES_ID, Blog.PERMISSION_DELETE, user ) && !adminUser.isAdmin( ) )
        {
            String strMessage = I18nService.getLocalizedString( ACCESS_DENIED_MESSAGE, getLocale( ) );
            throw new AccessDeniedException( strMessage );
        }
        // Get a List of the selected posts' IDs, from the confirmed request
        _listSelectedBlogIds = getSelectedBlogPostsIds( request );
        if ( _listSelectedBlogIds.isEmpty( ) )
        {
            addError( ERROR_ACTION_EXECUTION_FAILED, getLocale( ) );
            return redirectView( request, VIEW_MANAGE_BLOGS );
        }

        // Check if any of the selected post is being modified by another user
        if ( checkLockMultipleBlogs( request.getSession( ).getId( ) ) )
        {
            UrlItem url = new UrlItem( getActionUrl( VIEW_MANAGE_BLOGS ) );
            String strMessageUrl = AdminMessageService.getMessageUrl( request, BLOG_LOCKED, url.getUrl( ), AdminMessage.TYPE_STOP );
            return redirect( request, strMessageUrl );
        }
        for ( int docPublicationId : _listSelectedBlogIds )
        {
            Blog blog = BlogHome.findByPrimaryKey( docPublicationId );
            if ( blog == null )
            {
                continue;
            }
            if ( CollectionUtils.isNotEmpty( BlogPublicationHome.getDocPublicationByIdDoc( docPublicationId ) ) || !blog.isArchived( ) )
            {
                String strMessageUrl = AdminMessageService.getMessageUrl( request, MESSAGE_ERROR_DOCUMENT_IS_ACTIVE, AdminMessage.TYPE_STOP );

                return redirect( request, strMessageUrl );
            }
        }
        removeMultipleBlogs( _listSelectedBlogIds );
        HttpSession session = request.getSession();
        session.setAttribute( PARAMETER_INFO_MESSAGE,  getRemovedResultMessageKey( _listSelectedBlogIds ));
        return redirectView( request, VIEW_MANAGE_BLOGS );
    }
    private void removeMultipleBlogs( List<Integer> listBlogIds )
    {
        if( listBlogIds == null )
        {
            return;
        }
        for ( int blogId : listBlogIds )
        {
            if ( BlogPublicationHome.getDocPublicationByIdDoc( blogId ) != null && BlogPublicationHome.getDocPublicationByIdDoc( blogId ).size( ) > 0 )
            {
                BlogPublicationHome.removeByBlogId( blogId );
            }
            // as the deletion of one post: tags, attachments, versions and index too
            BlogService.getInstance( ).deleteBlog( blogId );
        }
    }
    /**
     * Display the confirmation message before one or multiple selected blog posts are removed
     *
     * @param request
     *            The Http request
     * @return the html code to confirm the action
     * @throws AccessDeniedException
     */
    @Action( value = ACTION_CONFIRM_ARCHIVE_BLOGS, securityTokenAction = ACTION_UPDATE_ARCHIVE_MULTIPLE_BLOGS, securityTokenDisabled = true )
    public String getConfirmArchiveBlogs( HttpServletRequest request ) throws AccessDeniedException
    {
        // Check if the user has the permission to archive a blog
        if ( !RBACService.isAuthorized( Blog.PROPERTY_RESOURCE_TYPE, RBAC.WILDCARD_RESOURCES_ID, Blog.PERMISSION_ARCHIVE,
                (User) getUser( ) ) )
        {
            throw new AccessDeniedException( UNAUTHORIZED );
        }

        _listSelectedBlogIds = getSelectedBlogPostsIds( request );
        if ( _listSelectedBlogIds.isEmpty( ) )
        {
            addError( ERROR_ACTION_EXECUTION_FAILED, getLocale( ) );
            return redirectView( request, VIEW_MANAGE_BLOGS );
        }

        // Check if one of the blog selected is currently locked. Display a message and redirect the user if it's the case
        if ( checkLockMultipleBlogs( request.getSession( ).getId( ) ) )
        {
            UrlItem url = new UrlItem( getActionUrl( VIEW_MANAGE_BLOGS ) );
            String strMessageUrl = AdminMessageService.getMessageUrl( request, BLOG_LOCKED, url.getUrl( ), AdminMessage.TYPE_STOP );
            return redirect( request, strMessageUrl );
        }

        UrlItem url = new UrlItem( getActionUrl( ACTION_UPDATE_ARCHIVE_MULTIPLE_BLOGS ) );
        url.addParameter( PARAMETER_SELECTED_BLOGS, _listSelectedBlogIds.stream( ).map( String::valueOf ).collect( Collectors.joining( "," ) ) );
        url.addParameter( PARAMETER_TO_ARCHIVE, String.valueOf( true ));
        String confirmationMessage;
        Boolean publishedBlog = false;

        // Check if there is published blogs
        for ( int blogId : _listSelectedBlogIds )
        {
            if ( BlogPublicationHome.getDocPublicationByIdDoc( blogId ) != null && !BlogPublicationHome.getDocPublicationByIdDoc( blogId ).isEmpty( ) )
            {
                publishedBlog = true;
                break;
            }
        }

        if ( _listSelectedBlogIds.size( ) > 1 )
        {
            confirmationMessage = publishedBlog ? MESSAGE_CONFIRM_ARCHIVE_MULTIPLE_PUBLISHED_BLOGS : MESSAGE_CONFIRM_ARCHIVE_MULTIPLE_BLOGS;

            Object [ ] messageArgs = {
                    _listSelectedBlogIds.size( )
            };
            return redirect( request, AdminMessageService.getMessageUrl( request, confirmationMessage, messageArgs, url.getUrl( ), AdminMessage.TYPE_CONFIRMATION ));
        }
        else
        {
            confirmationMessage = publishedBlog ? MESSAGE_CONFIRM_ARCHIVE_PUBLISHED_BLOG : MESSAGE_CONFIRM_ARCHIVE_BLOG;
            return redirect( request, AdminMessageService.getMessageUrl( request, confirmationMessage, url.getUrl( ), AdminMessage.TYPE_CONFIRMATION ));
        }
    }
    /**
     * Display the confirmation message before one or multiple selected blog posts are archived
     *
     * @param request
     *            The Http request
     * @return the html code to confirm the action
     * @throws AccessDeniedException
     */
    @Action( value = ACTION_CONFIRM_UNARCHIVE_BLOGS, securityTokenAction = ACTION_UPDATE_ARCHIVE_MULTIPLE_BLOGS, securityTokenDisabled = true )
    public String getConfirmUnarchiveBlogs( HttpServletRequest request ) throws AccessDeniedException
    {
        // Check if the user has the permission to archive a blog
        if ( !RBACService.isAuthorized( Blog.PROPERTY_RESOURCE_TYPE, RBAC.WILDCARD_RESOURCES_ID, Blog.PERMISSION_ARCHIVE,
                (User) getUser( ) ) )
        {
            String strMessage = I18nService.getLocalizedString( ACCESS_DENIED_MESSAGE, request.getLocale( ) );
            throw new AccessDeniedException( strMessage );
        }

        _listSelectedBlogIds = getSelectedBlogPostsIds( request );
        if ( _listSelectedBlogIds.isEmpty( ) )
        {
            addError( ERROR_ACTION_EXECUTION_FAILED, getLocale( ) );
            return redirectView( request, VIEW_MANAGE_BLOGS );
        }

        // Check if one of the blog selected is currently locked. Display a message and redirect the user if it's the case
        if ( checkLockMultipleBlogs( request.getSession( ).getId( ) ) )
        {
            UrlItem url = new UrlItem( getActionUrl( VIEW_MANAGE_BLOGS ) );
            String strMessageUrl = AdminMessageService.getMessageUrl( request, BLOG_LOCKED, url.getUrl( ), AdminMessage.TYPE_STOP );
            return redirect( request, strMessageUrl );
        }

        UrlItem url = new UrlItem( getActionUrl( ACTION_UPDATE_ARCHIVE_MULTIPLE_BLOGS ) );
        url.addParameter( PARAMETER_SELECTED_BLOGS, _listSelectedBlogIds.stream( ).map( String::valueOf ).collect( Collectors.joining( "," ) ) );
        url.addParameter( PARAMETER_TO_ARCHIVE, String.valueOf( false ));
        // Check if there's 1 or multiple posts being archived, to adapt the content of the displayed message
        String confirmationMessage = _listSelectedBlogIds.size( ) > 1 ? MESSAGE_CONFIRM_UNARCHIVE_MULTIPLE_BLOGS : MESSAGE_CONFIRM_UNARCHIVE_BLOG;
        if( _listSelectedBlogIds.size( ) > 1 )
        {
            Object [ ] messageArgs = {
                    _listSelectedBlogIds.size( )
            };
            return redirect( request, AdminMessageService.getMessageUrl( request, confirmationMessage, messageArgs, url.getUrl( ), AdminMessage.TYPE_CONFIRMATION ));
        }
        else
        {
            return redirect( request, AdminMessageService.getMessageUrl( request, confirmationMessage, url.getUrl( ), AdminMessage.TYPE_CONFIRMATION ) );
        }
    }

    /**
     * Handles the manual archiving of multiple blog posts
     *
     * @param request
     *            The Http request
     * @return the jsp URL to display the main blog posts' management view
     * @throws AccessDeniedException
     */
    @Action( ACTION_UPDATE_ARCHIVE_MULTIPLE_BLOGS )
    public String doArchiveMultipleBlog( HttpServletRequest request ) throws AccessDeniedException
    {
        User user = AdminUserService.getAdminUser( request );
        if ( !RBACService.isAuthorized( Blog.PROPERTY_RESOURCE_TYPE, RBAC.WILDCARD_RESOURCES_ID, Blog.PERMISSION_ARCHIVE, user ) )
        {
            String strMessage = I18nService.getLocalizedString( ACCESS_DENIED_MESSAGE, getLocale( ) );
            throw new AccessDeniedException( strMessage );
        }

        // Get a List of the selected posts' IDs, from the confirmed request
        _listSelectedBlogIds = getSelectedBlogPostsIds( request );
        if ( _listSelectedBlogIds.isEmpty( ) )
        {
            addError( ERROR_ACTION_EXECUTION_FAILED, getLocale( ) );
            return redirectView( request, VIEW_MANAGE_BLOGS );
        }

        // Check if any of the selected post is being modified by another user
        if ( checkLockMultipleBlogs( request.getSession( ).getId( ) ) )
        {
            UrlItem url = new UrlItem( getActionUrl( VIEW_MANAGE_BLOGS ) );
            String strMessageUrl = AdminMessageService.getMessageUrl( request, BLOG_LOCKED, url.getUrl( ), AdminMessage.TYPE_STOP );
            return redirect( request, strMessageUrl );
        }
        // Archive the selected blog posts
        Boolean bArchive = Boolean.parseBoolean( request.getParameter( PARAMETER_TO_ARCHIVE ) );
        updateArchiveMultipleBlogs( _listSelectedBlogIds, bArchive );
        HttpSession session = request.getSession();
        session.setAttribute( PARAMETER_INFO_MESSAGE, getArchivedResultMessageKey( bArchive, _listSelectedBlogIds ) );
        return redirectView( request, VIEW_MANAGE_BLOGS );
    }

    /**
     * Get the key of the message to display after the archiving of multiple blog posts
     * @param toArchived
     * @param listBlogIds
     * @return the key of the message to display
     */
    private String getArchivedResultMessageKey(Boolean toArchived, List<Integer> listBlogIds)
    {
        if(toArchived)
        {
            if(listBlogIds.size() == 1)
            {
                return INFO_BLOG_ARCHIVED;
            }
            else
            {
                return INFO_MULTIPLE_BLOGS_ARCHIVED;
            }
        }
        else
        {
            if(listBlogIds.size() == 1)
            {
                return INFO_BLOG_UNARCHIVED;
            }
            else
            {
                return INFO_MULTIPLE_BLOGS_UNARCHIVED;
            }
        }
    }
    /**
     * Get the key of the message to display after the removing of multiple blog posts
     * @param listBlogIds
     * @return the key of the message to display
     */
    private String getRemovedResultMessageKey(List<Integer> listBlogIds)
    {
        if(listBlogIds.size() == 1)
        {
            return INFO_BLOG_REMOVED;
        }
        else
        {
            return INFO_MULTIPLE_BLOGS_REMOVED;
        }
    }

    /**
     * Process a specific action on a selection of multiple blog post elements
     *
     * @param request
     *            The Http request
     * @return the URL to redirect to once the action is executed
     * @throws AccessDeniedException
     */
    @Action( ACTION_EXECUTE_SELECTED_ACTION )
    public String doExecuteSelectedAction( HttpServletRequest request ) throws AccessDeniedException
    {
        Locale locale = getLocale( );

        // Get the selected action
        int selectedActionId = getSelectedAction( request );
        // Get the IDs of the blog posts selected for the action
        _listSelectedBlogIds = getSelectedBlogPostsIds( request );

        // Check if the content retrieved is null. Redirect and display an error if it is the case
        if ( selectedActionId == -1 || CollectionUtils.isEmpty( _listSelectedBlogIds ) )
        {
            addError( ERROR_ACTION_EXECUTION_FAILED, locale );
            return redirectView( request, VIEW_MANAGE_BLOGS );
        }

        // Execute the action selected by the user
        if ( selectedActionId == 0 )
        {
            return redirectAction( request, ACTION_CONFIRM_ARCHIVE_BLOGS, _listSelectedBlogIds );
        }
        else if ( selectedActionId == 1 )
        {
            return redirectAction( request, ACTION_CONFIRM_UNARCHIVE_BLOGS, _listSelectedBlogIds );
        }
        else if ( selectedActionId == 2 )
            {
                return redirectAction( request, ACTION_CONFIRM_REMOVE_MULTIPLE_BLOGS, _listSelectedBlogIds );
            }
            else
            {
                addError( ERROR_ACTION_NOT_FOUND, locale );
                return redirectView( request, VIEW_MANAGE_BLOGS );
            }
    }

    /**
     * Redirect to an action of this controller
     *
     * @param request
     *            The Http request
     * @param strAction
     *            The action
     * @param listBlogIds
     *            The IDs of the selected blog posts
     * @return the redirection
     */
    private String redirectAction( HttpServletRequest request, String strAction, List<Integer> listBlogIds )
    {
        UrlItem url = new UrlItem( getControllerJsp( ) );
        url.addParameter( MVCUtils.PARAMETER_ACTION, strAction );
        url.addParameter( PARAMETER_SELECTED_BLOGS, listBlogIds.stream( ).map( String::valueOf ).collect( Collectors.joining( "," ) ) );

        return redirect( request, url.getUrl( ) );
    }

    /**
     * Get the value of the action selected by the user
     *
     * @param request
     *            The Http request
     * @return the ID of the selected action, or -1 if the value couldn't be parsed properly
     *
     */
    private int getSelectedAction( HttpServletRequest request )
    {
        // Retrieve the value of the selected action from the request
        String strSelectedActionId = request.getParameter( PARAMETER_SELECTED_BLOG_ACTION );
        if ( StringUtils.isNumeric( strSelectedActionId ) )
        {
            return Integer.parseInt( strSelectedActionId );
        }
        return -1;
    }


    /**
     * Get the IDs of the blog posts selected by the user
     *
     * @param request
     *            The Http request
     * @return a List of the selected IDs, or an empty List if no element was selected
     */
    private List<Integer> getSelectedBlogPostsIds( HttpServletRequest request )
    {
        // Retrieve an array containing the selected blog post IDs from the request
        String [ ] listSelectedBlogPosts = request.getParameterValues( PARAMETER_SELECTED_BLOGS );
        if ( ArrayUtils.isNotEmpty( listSelectedBlogPosts ) )
        {
            // Convert the value of the IDs from strings to integers and put them in a List
            return Arrays.stream( listSelectedBlogPosts ).flatMap( strIds -> Arrays.stream( strIds.split( "," ) ) )
                    .map( strId -> NumberUtils.toInt( strId, -1 ) ).filter( nId -> nId > 0 ).collect( Collectors.toList( ) );
        }
        return Collections.emptyList( );
    }


    /**
     * Check if the given blogs are locked
     *            The IDs of the blogs to check
     * @param strIdSession
     *            The ID of the session
     * @return true if one of the blogs is locked
     */
    private synchronized boolean checkLockMultipleBlogs( String strIdSession )
    {
        if( CollectionUtils.isEmpty( _listSelectedBlogIds ))
        {
            return false;
        }
        for ( int blogId : _listSelectedBlogIds )
        {
            // If one of the blogs is locked, return true
            if ( checkLockBlog( blogId, strIdSession ) )
            {
                return true;
            }
        }
        // None of the blogs is locked
        return false;
    }

    private void updateArchiveMultipleBlogs( List<Integer> listBlogIds, boolean bArchive )
    {
        if( listBlogIds == null )
        {
            return;
        }
        for ( int i = 0; i < listBlogIds.size( ); i++ )
        {
            Integer blogId = listBlogIds.get( i );
            BlogHome.updateBlogArchiveId(bArchive, blogId);
            Blog blog = BlogHome.findByPrimaryKey( blogId );
            if ( blog == null )
            {
                continue;
            }
            BlogSearchService.getInstance( ).updateDocument( blog );
            if( bArchive )
            {
                BlogPublicationHome.getDocPublicationByIdDoc( blogId );

                BlogPublicationHome.getDocPublicationByIdDoc( blogId );
                if ( BlogPublicationHome.getDocPublicationByIdDoc( blogId ) != null && BlogPublicationHome.getDocPublicationByIdDoc( blogId ).size( ) > 0 )
                {
                    BlogPublicationHome.removeByBlogId( blogId );
                }
            }
        }
    }

    /**
     * Lock blog
     *
     * @param nIdBlog
     *            The Id blog
     * @param strIdSession
     *            The Id session
     */
    private void lockBlog( int nIdBlog, String strIdSession )
    {

        _mapLockBlog.remove( nIdBlog );
        _mapLockBlog.put( nIdBlog, new BlogLock( strIdSession, System.currentTimeMillis( ) ) );

    }

    /**
     * Unlock Blog
     *
     * @param nIdBlog
     *            The id Blog
     */
    private void unLockBlog( int nIdBlog )
    {

        _mapLockBlog.remove( nIdBlog );

    }

    /**
     * Unlock Blogs By Session Id
     *
     * @param strIdSession
     *            The Id session
     */
    public static void unLockedBlogByIdSession( String strIdSession )
    {

        _mapLockBlog.values( ).removeIf( id -> id.getSessionId( ).equals( strIdSession ) );
    }

    /**
     * Unlock the blog if the lock clearance time has passed
     *
     * @param nTime
     *            the clearance time
     */
    public static void unLockedBlogByTime( long nTime )
    {

        long currentTime = System.currentTimeMillis( );
        _mapLockBlog.values( ).removeIf( id -> id.getTime( ) + nTime < currentTime );
    }

    /**
     * Gets the current
     *
     * @return the current date in sql format
     */
    public java.sql.Timestamp getSqlDate( )
    {
        java.util.Date utilDate = new java.util.Date( );
        java.sql.Timestamp sqlDate = new java.sql.Timestamp( utilDate.getTime( ) );

        return ( sqlDate );
    }

}
